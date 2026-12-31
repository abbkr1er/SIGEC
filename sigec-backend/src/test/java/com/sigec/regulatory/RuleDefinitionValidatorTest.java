package com.sigec.regulatory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

import com.sigec.regulatory.RuleDefinitionValidator.Kind;
import com.sigec.regulatory.RuleDefinitionValidator.ValueType;

class RuleDefinitionValidatorTest {

    private static final String BASE = """
            {
              "schemaVersion":1,
              "parameters":[
                {"name":"floor","type":"MONEY","currency":"EUR","value":"100.00"},
                {"name":"ratio","type":"RATIO","value":"0.7"}
              ],
              "conditions":[{"op":"GTE","args":[{"fact":"base"},{"parameter":"floor"}]}],
              "exemptions":[],
              "formula":{"op":"MUL","args":[{"fact":"base"},{"parameter":"ratio"}]}
            }
            """;

    private RuleDefinitionValidator validator() {
        return new RuleDefinitionValidator(Map.of("base", new ValueType(Kind.MONEY, "EUR")), Set.of("EUR", "XAF"));
    }

    @Test
    void acceptsTypedDocumentAndReplacementExemption() {
        String rule = BASE.replace("\"exemptions\":[]", """
                "exemptions":[{"priority":1,
                  "when":{"op":"LT","args":[{"fact":"base"},{"parameter":"floor"}]},
                  "effect":{"kind":"REPLACE","formula":{"fact":"base"}}}]
                """);
        var result = validator().validate(rule);
        assertThat(result.resultType()).isEqualTo(new ValueType(Kind.MONEY, "EUR"));
        assertThat(result.expressionNodes()).isPositive();
    }

    @Test
    void rejectsCodeUnknownFieldsAndDuplicateKeys() {
        rejects(BASE.replace("\"MUL\"", "\"java.lang.Runtime\""));
        rejects(BASE.replace("\"formula\":", "\"script\":\"return 1\",\"formula\":"));
        rejects(BASE.replace("\"schemaVersion\":1", "\"schemaVersion\":1,\"schemaVersion\":1"));
        rejects(BASE + " true");
        rejects(BASE.replace("\"exemptions\":[]", """
                "exemptions":[{"priority":1,"when":{"literal":{"type":"BOOLEAN","value":true}},
                  "effect":{"kind":"SKIP","script":"x"}}]
                """));
    }

    @Test
    void rejectsUnknownReferencesAndWrongTypes() {
        rejects(BASE.replace("\"base\"", "\"secret\""));
        rejects(BASE.replace("\"ratio\"}", "\"missing\"}"));
        rejects(BASE.replace("\"currency\":\"EUR\"", "\"currency\":\"USD\""));
        rejects(BASE.replace("\"currency\":\"EUR\"", "\"currency\":\"XAF\""));
        rejects(BASE.replace("\"value\":\"100.00\"", "\"value\":100.00"));
        rejects(BASE.replace("\"value\":\"100.00\"", "\"value\":\"1.123456789\""));
        String countFormula = BASE.replace("{\"fact\":\"base\"},{\"parameter\":\"ratio\"}]}",
                "{\"fact\":\"items\"},{\"parameter\":\"ratio\"}]}");
        assertThatThrownBy(() -> new RuleDefinitionValidator(
                Map.of("base", new ValueType(Kind.MONEY, "EUR"), "items", new ValueType(Kind.COUNT, null)),
                Set.of("EUR")).validate(countFormula))
                .isInstanceOf(InvalidRuleDefinitionException.class);
    }

    @Test
    void rejectsBadDatesDivisionByZeroAndConflictingBounds() {
        rejects(BASE.replace("\"parameters\":[", """
                "parameters":[{"name":"effective","type":"DATE","value":"2026-02-30"},
                """));
        assertThat(validator().validate(BASE.replace("\"parameters\":[", """
                "parameters":[{"name":"effective","type":"DATE","value":"2026-12-30"},
                """)).resultType()).isEqualTo(new ValueType(Kind.MONEY, "EUR"));
        rejects(BASE.replace("\"MUL\"", "\"DIV\"").replace("\"0.7\"", "\"0\""));
        String upperBound = "{\"op\":\"LT\",\"args\":[{\"fact\":\"base\"},"
                + "{\"literal\":{\"type\":\"MONEY\",\"currency\":\"EUR\",\"value\":\"100.00\"}}]}";
        rejects(BASE.replace("\"exemptions\":[]", "\"exemptions\":[]")
                .replace("\"conditions\":[", "\"conditions\":[" + upperBound + ","));
    }

    @Test
    void enforcesSizeDepthNodesAndTimeBudget() {
        rejects(BASE + " ".repeat(32_768));
        String nested = "{\"fact\":\"base\"}";
        for (int i = 0; i < 9; i++) {
            nested = "{\"op\":\"ADD\",\"args\":[" + nested + ",{\"fact\":\"base\"}]}";
        }
        rejects(BASE.replace("{\"op\":\"MUL\",\"args\":[{\"fact\":\"base\"},{\"parameter\":\"ratio\"}]}", nested));

        String comparison = "{\"op\":\"GTE\",\"args\":[{\"fact\":\"base\"},{\"parameter\":\"floor\"}]}";
        StringBuilder manyConditions = new StringBuilder();
        for (int i = 0; i < 32; i++) {
            if (i > 0) {
                manyConditions.append(',');
            }
            manyConditions.append(comparison);
        }
        StringBuilder manyExemptions = new StringBuilder();
        for (int i = 1; i <= 16; i++) {
            if (i > 1) {
                manyExemptions.append(',');
            }
            manyExemptions.append("{\"priority\":").append(i).append(",\"when\":")
                    .append(comparison).append(",\"effect\":{\"kind\":\"SKIP\"}}");
        }
        String tooManyNodes = BASE.replace("\"conditions\":[" + comparison + "]",
                "\"conditions\":[" + manyConditions + "]")
                .replace("\"exemptions\":[]", "\"exemptions\":[" + manyExemptions + "]");
        assertThatThrownBy(() -> validator().validate(tooManyNodes))
                .isInstanceOf(InvalidRuleDefinitionException.class)
                .hasMessageContaining("complexe");

        AtomicLong clock = new AtomicLong();
        var timed = new RuleDefinitionValidator(Map.of("base", new ValueType(Kind.MONEY, "EUR")),
                Set.of("EUR"), () -> clock.getAndAdd(1_000_000_001L));
        assertThatThrownBy(() -> timed.validate(BASE))
                .isInstanceOf(InvalidRuleDefinitionException.class)
                .hasMessageContaining("Délai");
    }

    private void rejects(String rule) {
        assertThatThrownBy(() -> validator().validate(rule))
                .isInstanceOf(InvalidRuleDefinitionException.class);
    }
}
