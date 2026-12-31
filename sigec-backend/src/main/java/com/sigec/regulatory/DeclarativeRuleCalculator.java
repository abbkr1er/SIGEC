package com.sigec.regulatory;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;

import com.sigec.regulatory.RuleDefinitionValidator.Kind;
import com.sigec.regulatory.RuleDefinitionValidator.ValueType;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Bounded interpreter for the version-1 declarative grammar. No code or network execution. */
public final class DeclarativeRuleCalculator {
    private static final Pattern DECIMAL = Pattern.compile("-?[0-9]{1,18}(\\.[0-9]{1,12})?");
    private static final long MAX_NANOS = 1_000_000_000L;
    private static final int MAX_OPERATIONS = 128;
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final Map<String, ValueType> factSchema;
    private final RuleDefinitionValidator validator;
    private final LongSupplier monotonicClock;

    public DeclarativeRuleCalculator(Map<String, ValueType> factSchema, Set<String> currencies) {
        this(factSchema, currencies, System::nanoTime);
    }

    DeclarativeRuleCalculator(Map<String, ValueType> factSchema, Set<String> currencies,
            LongSupplier monotonicClock) {
        this.factSchema = Map.copyOf(factSchema);
        this.validator = new RuleDefinitionValidator(factSchema, currencies);
        this.monotonicClock = Objects.requireNonNull(monotonicClock);
    }

    public Evaluation evaluate(String dsl, Map<String, Fact> facts) {
        validator.validate(dsl);
        JsonNode root;
        try {
            root = JSON.readTree(dsl);
        } catch (JacksonException impossibleAfterValidation) {
            throw new RuleEvaluationException("Définition illisible", impossibleAfterValidation);
        }
        Map<String, Value> inputs = new HashMap<>();
        for (var supplied : Map.copyOf(facts).entrySet()) {
            ValueType expected = factSchema.get(supplied.getKey());
            if (expected == null || !expected.equals(supplied.getValue().type())) {
                throw new RuleEvaluationException("Fait inconnu ou type incohérent");
            }
            inputs.put(supplied.getKey(), parse(expected, supplied.getValue().raw()));
        }
        Map<String, Value> parameters = new HashMap<>();
        for (JsonNode parameter : root.get("parameters")) {
            ValueType type = type(parameter);
            parameters.put(parameter.get("name").asText(), parse(type, raw(parameter.get("value"))));
        }
        Budget budget = new Budget(monotonicClock.getAsLong());
        for (JsonNode condition : root.get("conditions")) {
            if (!(Boolean) expression(condition, inputs, parameters, budget, 1).value()) {
                return new Evaluation(Outcome.NOT_APPLICABLE, null, null,
                        "CONDITION_FALSE", budget.operations);
            }
        }
        JsonNode selected = null;
        int priority = Integer.MIN_VALUE;
        for (JsonNode exemption : root.get("exemptions")) {
            if ((Boolean) expression(exemption.get("when"), inputs, parameters, budget, 1).value()
                    && exemption.get("priority").asInt() > priority) {
                selected = exemption.get("effect");
                priority = exemption.get("priority").asInt();
            }
        }
        if (selected != null && "SKIP".equals(selected.get("kind").asText())) {
            return new Evaluation(Outcome.EXEMPT, null, null, "EXPLICIT_EXEMPTION", budget.operations);
        }
        JsonNode formula = selected == null ? root.get("formula") : selected.get("formula");
        Value result = expression(formula, inputs, parameters, budget, 1);
        BigDecimal amount = (BigDecimal) result.value();
        return new Evaluation(Outcome.APPLIED, result.type(), amount, "FORMULA", budget.operations);
    }

    private Value expression(JsonNode node, Map<String, Value> facts, Map<String, Value> parameters,
            Budget budget, int depth) {
        budget.tick(depth);
        if (node.has("fact")) {
            Value value = facts.get(node.get("fact").asText());
            if (value == null) throw new RuleEvaluationException("Fait requis absent");
            return value;
        }
        if (node.has("parameter")) {
            return parameters.get(node.get("parameter").asText());
        }
        if (node.has("literal")) {
            JsonNode literal = node.get("literal");
            return parse(type(literal), raw(literal.get("value")));
        }
        String op = node.get("op").asText();
        JsonNode args = node.get("args");
        Value a = expression(args.get(0), facts, parameters, budget, depth + 1);
        Value b = args.size() == 2 ? expression(args.get(1), facts, parameters, budget, depth + 1) : null;
        return switch (op) {
            case "ADD" -> numeric(a.type(), number(a).add(number(b)));
            case "SUB" -> numeric(a.type(), number(a).subtract(number(b)));
            case "MUL" -> numeric(a.type().kind() == Kind.RATIO ? b.type() : a.type(),
                    number(a).multiply(number(b)));
            case "DIV" -> {
                if (number(b).signum() == 0) throw new RuleEvaluationException("Division dynamique par zéro");
                ValueType resultType = b.type().kind() == Kind.RATIO ? a.type()
                        : new ValueType(Kind.RATIO, null);
                try {
                    yield numeric(resultType, number(a).divide(number(b)));
                } catch (ArithmeticException nonTerminating) {
                    throw new RuleEvaluationException("Division non exacte sans arrondi approuvé", nonTerminating);
                }
            }
            case "MIN" -> numeric(a.type(), number(a).min(number(b)));
            case "MAX" -> numeric(a.type(), number(a).max(number(b)));
            case "EQ" -> bool(equal(a, b));
            case "LT" -> bool(compare(a, b) < 0);
            case "LTE" -> bool(compare(a, b) <= 0);
            case "GT" -> bool(compare(a, b) > 0);
            case "GTE" -> bool(compare(a, b) >= 0);
            case "AND" -> bool((Boolean) a.value() && (Boolean) b.value());
            case "OR" -> bool((Boolean) a.value() || (Boolean) b.value());
            case "NOT" -> bool(!(Boolean) a.value());
            default -> throw new RuleEvaluationException("Opérateur non pris en charge");
        };
    }

    private static ValueType type(JsonNode node) {
        Kind kind = Kind.valueOf(node.get("type").asText());
        return new ValueType(kind, node.has("currency") ? node.get("currency").asText() : null);
    }

    private static String raw(JsonNode node) {
        return node.isBoolean() ? Boolean.toString(node.asBoolean()) : node.asText();
    }

    private static Value parse(ValueType type, String raw) {
        Object parsed;
        try {
            parsed = switch (type.kind()) {
                case MONEY, RATIO, COUNT, DAYS -> {
                    if (!DECIMAL.matcher(raw).matches()) throw new RuleEvaluationException("Décimal invalide");
                    BigDecimal number = new BigDecimal(raw);
                    checkCapacity(type, number);
                    yield number;
                }
                case DATE -> {
                    LocalDate date = LocalDate.parse(raw);
                    if (!raw.equals(date.toString())) throw new RuleEvaluationException("Date non canonique");
                    yield date;
                }
                case BOOLEAN -> {
                    if (!"true".equals(raw) && !"false".equals(raw)) {
                        throw new RuleEvaluationException("Booléen invalide");
                    }
                    yield Boolean.parseBoolean(raw);
                }
                case TEXT -> raw;
            };
        } catch (DateTimeException invalid) {
            throw new RuleEvaluationException("Date invalide", invalid);
        }
        return new Value(type, parsed);
    }

    private static Value numeric(ValueType type, BigDecimal number) {
        checkCapacity(type, number);
        return new Value(type, number);
    }

    private static void checkCapacity(ValueType type, BigDecimal number) {
        BigDecimal normalized = number.stripTrailingZeros();
        int fractional = Math.max(0, normalized.scale());
        int whole = Math.max(0, normalized.precision() - normalized.scale());
        if (type.kind() == Kind.MONEY && (whole > 16 || fractional > 8)
                || type.kind() == Kind.RATIO && (whole > 18 || fractional > 12)
                || (type.kind() == Kind.COUNT || type.kind() == Kind.DAYS)
                    && (whole > 18 || fractional > 0)) {
            throw new RuleEvaluationException("Résultat hors capacité ou unité fractionnaire");
        }
    }

    private static BigDecimal number(Value value) {
        return (BigDecimal) value.value();
    }

    private static int compare(Value a, Value b) {
        return a.value() instanceof BigDecimal ? number(a).compareTo(number(b))
                : ((LocalDate) a.value()).compareTo((LocalDate) b.value());
    }

    private static boolean equal(Value a, Value b) {
        return a.value() instanceof BigDecimal ? number(a).compareTo(number(b)) == 0
                : a.value().equals(b.value());
    }

    private static Value bool(boolean value) {
        return new Value(new ValueType(Kind.BOOLEAN, null), value);
    }

    public enum Outcome { APPLIED, NOT_APPLICABLE, EXEMPT }

    public record Fact(ValueType type, String raw) {
        public Fact {
            Objects.requireNonNull(type);
            Objects.requireNonNull(raw);
        }
    }

    public record Evaluation(Outcome outcome, ValueType type, BigDecimal value,
            String reason, int operations) { }

    private record Value(ValueType type, Object value) { }

    private final class Budget {
        final long started;
        int operations;

        Budget(long started) {
            this.started = started;
        }

        void tick(int depth) {
            if (++operations > MAX_OPERATIONS || depth > 8
                    || monotonicClock.getAsLong() - started > MAX_NANOS) {
                throw new RuleEvaluationException("Limite d'exécution dépassée");
            }
        }
    }
}
