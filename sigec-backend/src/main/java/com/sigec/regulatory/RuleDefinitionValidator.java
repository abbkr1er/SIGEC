package com.sigec.regulatory;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;

import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadConstraints;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/** Validates a bounded, typed rule document. It never evaluates a rule or persists it. */
public final class RuleDefinitionValidator {

    private static final int MAX_BYTES = 32_768;
    private static final int MAX_NODES = 128;
    private static final int MAX_DEPTH = 8;
    private static final long MAX_NANOS = 1_000_000_000L;
    private static final Pattern IDENTIFIER = Pattern.compile("[a-z][a-zA-Z0-9_]{0,63}");
    private static final Pattern DECIMAL = Pattern.compile("-?[0-9]{1,18}(\\.[0-9]{1,12})?");
    private static final ObjectMapper JSON = JsonMapper.builder(JsonFactory.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .streamReadConstraints(StreamReadConstraints.builder()
                    .maxNestingDepth(24).maxDocumentLength(MAX_BYTES).maxTokenCount(1024)
                    .maxNameLength(64).maxStringLength(256).maxNumberLength(32).build())
            .build())
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    private final Map<String, ValueType> facts;
    private final Set<String> currencies;
    private final LongSupplier clock;
    private final Map<String, TypedValue> parameters = new HashMap<>();
    private long started;
    private int nodes;

    public RuleDefinitionValidator(Map<String, ValueType> facts, Set<String> currencies) {
        this(facts, currencies, System::nanoTime);
    }

    RuleDefinitionValidator(Map<String, ValueType> facts, Set<String> currencies, LongSupplier clock) {
        this.facts = Map.copyOf(facts);
        this.currencies = Set.copyOf(currencies);
        this.clock = clock;
        for (var fact : this.facts.entrySet()) {
            identifier(fact.getKey());
            checkType(Objects.requireNonNull(fact.getValue()));
        }
    }

    public synchronized ValidatedRule validate(String document) {
        started = clock.getAsLong();
        nodes = 0;
        parameters.clear();
        if (document == null || document.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw invalid("Taille du document invalide");
        }
        final JsonNode root;
        try {
            root = JSON.readTree(document);
        } catch (JacksonException ex) {
            throw new InvalidRuleDefinitionException("JSON de règle invalide", ex);
        }
        fields(root, Set.of("schemaVersion", "parameters", "conditions", "exemptions", "formula"));
        if (!integer(root.get("schemaVersion"), 1, 1)) {
            throw invalid("Version du schéma non prise en charge");
        }
        JsonNode parameterList = array(root.get("parameters"), 64);
        for (JsonNode parameter : parameterList) {
            fields(parameter, Set.of("name", "type", "currency", "value"));
            String name = identifier(string(parameter.get("name")));
            if (facts.containsKey(name) || parameters.containsKey(name)) {
                throw invalid("Nom de paramètre en conflit");
            }
            ValueType type = valueType(parameter);
            parameters.put(name, new TypedValue(type, constant(parameter.get("value"), type)));
        }

        JsonNode conditionList = array(root.get("conditions"), 32);
        if (conditionList.isEmpty()) {
            throw invalid("Au moins une condition est requise");
        }
        List<JsonNode> conditions = new ArrayList<>();
        for (JsonNode condition : conditionList) {
            if (!expression(condition, 1).type().kind().equals(Kind.BOOLEAN)) {
                throw invalid("Une condition doit être booléenne");
            }
            conditions.add(condition);
        }
        detectContradictions(conditions);

        JsonNode exemptions = array(root.get("exemptions"), 16);
        Set<Integer> priorities = new HashSet<>();
        for (JsonNode exemption : exemptions) {
            fields(exemption, Set.of("when", "effect", "priority"));
            if (!expression(exemption.get("when"), 1).type().kind().equals(Kind.BOOLEAN)) {
                throw invalid("La condition d'exemption doit être booléenne");
            }
            JsonNode priority = exemption.get("priority");
            if (!integer(priority, 1, 16) || !priorities.add(priority.asInt())) {
                throw invalid("Priorité d'exemption invalide ou dupliquée");
            }
            JsonNode effect = exemption.get("effect");
            fields(effect, Set.of("kind", "formula"));
            String kind = string(effect.get("kind"));
            if ("SKIP".equals(kind)) {
                if (effect.has("formula")) {
                    throw invalid("SKIP ne prend pas de formule");
                }
            } else if ("REPLACE".equals(kind)) {
                if (!expression(effect.get("formula"), 1).type().equals(expressionType(root.get("formula")))) {
                    throw invalid("La formule de remplacement change l'unité du résultat");
                }
            } else {
                throw invalid("Effet d'exemption inconnu");
            }
        }
        ValueType resultType = expression(root.get("formula"), 1).type();
        if (resultType.kind() != Kind.MONEY && resultType.kind() != Kind.RATIO
                && resultType.kind() != Kind.COUNT && resultType.kind() != Kind.DAYS) {
            throw invalid("La formule doit produire une valeur numérique");
        }
        return new ValidatedRule(resultType, nodes);
    }

    private ValueType expressionType(JsonNode node) {
        return expression(node, 1).type();
    }

    private TypedValue expression(JsonNode node, int depth) {
        tick();
        if (++nodes > MAX_NODES || depth > MAX_DEPTH) {
            throw invalid("Expression trop complexe");
        }
        if (node == null || !node.isObject()) {
            throw invalid("Expression attendue");
        }
        if (node.has("fact")) {
            fields(node, Set.of("fact"));
            ValueType type = facts.get(identifier(string(node.get("fact"))));
            if (type == null) {
                throw invalid("Fait inconnu");
            }
            return new TypedValue(type, null);
        }
        if (node.has("parameter")) {
            fields(node, Set.of("parameter"));
            TypedValue value = parameters.get(identifier(string(node.get("parameter"))));
            if (value == null) {
                throw invalid("Paramètre inconnu");
            }
            return value;
        }
        if (node.has("literal")) {
            fields(node, Set.of("literal"));
            JsonNode literal = node.get("literal");
            fields(literal, Set.of("type", "currency", "value"));
            ValueType type = valueType(literal);
            return new TypedValue(type, constant(literal.get("value"), type));
        }
        fields(node, Set.of("op", "args"));
        String op = string(node.get("op"));
        JsonNode args = array(node.get("args"), 2);
        int arity = "NOT".equals(op) ? 1 : 2;
        if (args.size() != arity) {
            throw invalid("Arité d'opérateur invalide");
        }
        TypedValue left = expression(args.get(0), depth + 1);
        TypedValue right = arity == 2 ? expression(args.get(1), depth + 1) : null;
        ValueType a = left.type();
        ValueType b = right == null ? null : right.type();
        return switch (op) {
            case "ADD", "SUB", "MIN", "MAX" -> {
                sameNumeric(a, b);
                yield new TypedValue(a, null);
            }
            case "MUL" -> {
                if (a.kind() == Kind.RATIO && scalable(b)) {
                    yield new TypedValue(b, null);
                }
                if (b.kind() == Kind.RATIO && scalable(a)) {
                    yield new TypedValue(a, null);
                }
                throw invalid("Types incompatibles pour MUL");
            }
            case "DIV" -> {
                if (right.constant() instanceof BigDecimal divisor && divisor.signum() == 0) {
                    throw invalid("Division par zéro");
                }
                if (b.kind() == Kind.RATIO && scalable(a)) {
                    yield new TypedValue(a, null);
                }
                sameNumeric(a, b);
                yield new TypedValue(new ValueType(Kind.RATIO, null), null);
            }
            case "EQ" -> {
                same(a, b);
                yield bool();
            }
            case "LT", "LTE", "GT", "GTE" -> {
                same(a, b);
                if (!numeric(a) && a.kind() != Kind.DATE) {
                    throw invalid("Type non ordonnable");
                }
                yield bool();
            }
            case "AND", "OR" -> {
                booleanType(a);
                booleanType(b);
                yield bool();
            }
            case "NOT" -> {
                booleanType(a);
                yield bool();
            }
            default -> throw invalid("Opérateur inconnu");
        };
    }

    private void detectContradictions(List<JsonNode> conditions) {
        Map<String, Bounds> bounds = new HashMap<>();
        for (JsonNode condition : conditions) {
            collectBounds(condition, bounds);
        }
    }

    private void collectBounds(JsonNode node, Map<String, Bounds> bounds) {
        if (node.has("op") && "AND".equals(node.get("op").asText())) {
            collectBounds(node.get("args").get(0), bounds);
            collectBounds(node.get("args").get(1), bounds);
            return;
        }
        if (node.has("literal") && node.get("literal").get("value").isBoolean()
                && !node.get("literal").get("value").asBoolean()) {
            throw invalid("Condition toujours fausse");
        }
        if (!node.has("op") || !Set.of("EQ", "LT", "LTE", "GT", "GTE").contains(node.get("op").asText())) {
            return;
        }
        JsonNode args = node.get("args");
        JsonNode lhs = args.get(0);
        JsonNode rhs = args.get(1);
        if (!lhs.has("fact")) {
            return;
        }
        String fact = lhs.get("fact").asText();
        Object value = rhs.has("literal") ? constant(rhs.get("literal").get("value"), valueType(rhs.get("literal")))
                : rhs.has("parameter") ? parameters.get(rhs.get("parameter").asText()).constant() : null;
        if (!(value instanceof BigDecimal number) || !numeric(facts.get(fact))) {
            return;
        }
        Bounds range = bounds.computeIfAbsent(fact, ignored -> new Bounds());
        range.add(node.get("op").asText(), number);
    }

    private ValueType valueType(JsonNode node) {
        String name = string(node.get("type"));
        Kind kind;
        try {
            kind = Kind.valueOf(name);
        } catch (IllegalArgumentException ex) {
            throw invalid("Type inconnu");
        }
        String currency = node.has("currency") ? string(node.get("currency")) : null;
        ValueType type = new ValueType(kind, currency);
        checkType(type);
        return type;
    }

    private void checkType(ValueType type) {
        Objects.requireNonNull(type.kind());
        if (type.kind() == Kind.MONEY) {
            if (type.currency() == null || !type.currency().matches("[A-Z]{3}") || !currencies.contains(type.currency())) {
                throw invalid("Devise inconnue");
            }
        } else if (type.currency() != null) {
            throw invalid("Devise inattendue");
        }
    }

    private Object constant(JsonNode node, ValueType type) {
        if (node == null) {
            throw invalid("Valeur absente");
        }
        return switch (type.kind()) {
            case MONEY, RATIO, COUNT, DAYS -> {
                String raw = string(node);
                if (!DECIMAL.matcher(raw).matches()) {
                    throw invalid("Décimal invalide");
                }
                BigDecimal value = new BigDecimal(raw);
                if (type.kind() == Kind.MONEY && (value.precision() - value.scale() > 16 || value.scale() > 8)) {
                    throw invalid("Montant hors capacité");
                }
                if ((type.kind() == Kind.COUNT || type.kind() == Kind.DAYS) && value.scale() != 0) {
                    throw invalid("Entier attendu");
                }
                yield value;
            }
            case DATE -> {
                try {
                    String raw = string(node);
                    LocalDate date = LocalDate.parse(raw);
                    if (!raw.equals(date.toString())) {
                        throw invalid("Date non canonique");
                    }
                    yield date;
                } catch (DateTimeException ex) {
                    throw invalid("Date invalide");
                }
            }
            case BOOLEAN -> {
                if (!node.isBoolean()) {
                    throw invalid("Booléen attendu");
                }
                yield node.asBoolean();
            }
            case TEXT -> string(node);
        };
    }

    private void tick() {
        if (clock.getAsLong() - started > MAX_NANOS) {
            throw invalid("Délai de validation dépassé");
        }
    }

    private static JsonNode array(JsonNode node, int max) {
        if (node == null || !node.isArray() || node.size() > max) {
            throw invalid("Liste absente ou trop longue");
        }
        return node;
    }

    private static void fields(JsonNode node, Set<String> allowed) {
        if (node == null || !node.isObject()) {
            throw invalid("Objet attendu");
        }
        for (var field : node.properties()) {
            if (!allowed.contains(field.getKey())) {
                throw invalid("Champ non autorisé : " + field.getKey());
            }
        }
    }

    private static boolean integer(JsonNode node, int min, int max) {
        return node != null && node.isInt() && node.asInt() >= min && node.asInt() <= max;
    }

    private static String string(JsonNode node) {
        if (node == null || !node.isTextual()) {
            throw invalid("Chaîne attendue");
        }
        return node.asText();
    }

    private static String identifier(String name) {
        if (!IDENTIFIER.matcher(name).matches()) {
            throw invalid("Identifiant invalide");
        }
        return name;
    }

    private static void same(ValueType a, ValueType b) {
        if (!a.equals(b)) {
            throw invalid("Types ou devises incompatibles");
        }
    }

    private static void sameNumeric(ValueType a, ValueType b) {
        same(a, b);
        if (!numeric(a)) {
            throw invalid("Type numérique attendu");
        }
    }

    private static boolean numeric(ValueType type) {
        return type.kind() == Kind.MONEY || type.kind() == Kind.RATIO
                || type.kind() == Kind.COUNT || type.kind() == Kind.DAYS;
    }

    private static boolean scalable(ValueType type) {
        return type.kind() == Kind.MONEY || type.kind() == Kind.RATIO;
    }

    private static void booleanType(ValueType type) {
        if (type.kind() != Kind.BOOLEAN) {
            throw invalid("Booléen attendu");
        }
    }

    private static TypedValue bool() {
        return new TypedValue(new ValueType(Kind.BOOLEAN, null), null);
    }

    private static InvalidRuleDefinitionException invalid(String message) {
        return new InvalidRuleDefinitionException(message);
    }

    public enum Kind { MONEY, RATIO, COUNT, DAYS, DATE, BOOLEAN, TEXT }

    public record ValueType(Kind kind, String currency) { }

    public record ValidatedRule(ValueType resultType, int expressionNodes) { }

    private record TypedValue(ValueType type, Object constant) { }

    private static final class Bounds {
        private BigDecimal lower;
        private boolean lowerStrict;
        private BigDecimal upper;
        private boolean upperStrict;

        void add(String op, BigDecimal value) {
            if (Set.of("GT", "GTE", "EQ").contains(op)) {
                boolean strict = "GT".equals(op);
                if (lower == null || value.compareTo(lower) > 0 || (value.compareTo(lower) == 0 && strict)) {
                    lower = value;
                    lowerStrict = strict;
                }
            }
            if (Set.of("LT", "LTE", "EQ").contains(op)) {
                boolean strict = "LT".equals(op);
                if (upper == null || value.compareTo(upper) < 0 || (value.compareTo(upper) == 0 && strict)) {
                    upper = value;
                    upperStrict = strict;
                }
            }
            if (lower != null && upper != null) {
                int comparison = lower.compareTo(upper);
                if (comparison > 0 || (comparison == 0 && (lowerStrict || upperStrict))) {
                    throw invalid("Conditions contradictoires");
                }
            }
        }
    }
}
