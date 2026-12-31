package com.sigec.regulatory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.sigec.regulatory.DeclarativeRuleCalculator.Fact;
import com.sigec.regulatory.DeclarativeRuleCalculator.Outcome;
import com.sigec.regulatory.RuleDefinitionValidator.Kind;
import com.sigec.regulatory.RuleDefinitionValidator.ValueType;

class DeclarativeRuleCalculatorTest {
    private static final ValueType EUR = new ValueType(Kind.MONEY, "EUR");

    @Test
    void comparesSyntheticSeventyAndEightyWithoutRounding() {
        DeclarativeRuleCalculator calculator = calculator();
        var facts = Map.of("base", new Fact(EUR, "600000.00"));
        var oldValue = calculator.evaluate(dsl("0.70"), facts);
        var newValue = calculator.evaluate(dsl("0.80"), facts);
        assertThat(oldValue.outcome()).isEqualTo(Outcome.APPLIED);
        assertThat(oldValue.value()).isEqualByComparingTo(new BigDecimal("420000.00"));
        assertThat(newValue.value()).isEqualByComparingTo(new BigDecimal("480000.00"));
        assertThat(newValue.type()).isEqualTo(EUR);
    }

    @Test
    void rejectsMissingFactsDynamicZeroNonExactDivisionAndOverflow() {
        DeclarativeRuleCalculator calculator = calculator();
        assertThatThrownBy(() -> calculator.evaluate(dsl("0.70"), Map.of()))
                .isInstanceOf(RuleEvaluationException.class).hasMessageContaining("absent");
        String divide = dsl("0.70").replace("\"MUL\"", "\"DIV\"")
                .replace("{\"parameter\":\"rate\"}", "{\"fact\":\"divisor\"}");
        DeclarativeRuleCalculator withDivisor = new DeclarativeRuleCalculator(
                Map.of("base", EUR, "divisor", new ValueType(Kind.RATIO, null)), Set.of("EUR"));
        assertThatThrownBy(() -> withDivisor.evaluate(divide,
                Map.of("base", new Fact(EUR, "1"),
                        "divisor", new Fact(new ValueType(Kind.RATIO, null), "0"))))
                .isInstanceOf(RuleEvaluationException.class).hasMessageContaining("zéro");
        assertThatThrownBy(() -> withDivisor.evaluate(divide,
                Map.of("base", new Fact(EUR, "1"),
                        "divisor", new Fact(new ValueType(Kind.RATIO, null), "3"))))
                .isInstanceOf(RuleEvaluationException.class).hasMessageContaining("non exacte");
        assertThatThrownBy(() -> calculator.evaluate(dsl("999999999999999999"),
                Map.of("base", new Fact(EUR, "9999999999999999"))))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void appliesExplicitExemptionAndConditions() {
        DeclarativeRuleCalculator calculator = calculator();
        String exemption = dsl("0.70").replace("\"exemptions\":[]", """
                "exemptions":[{"priority":1,"when":{"literal":{"type":"BOOLEAN","value":true}},
                  "effect":{"kind":"SKIP"}}]
                """);
        assertThat(calculator.evaluate(exemption, Map.of("base", new Fact(EUR, "100"))).outcome())
                .isEqualTo(Outcome.EXEMPT);
        String condition = dsl("0.70").replace("""
                {"literal":{"type":"BOOLEAN","value":true}}
                """.trim(), """
                {"op":"GT","args":[{"fact":"base"},
                 {"literal":{"type":"MONEY","currency":"EUR","value":"100"}}]}
                """.trim());
        assertThat(calculator.evaluate(condition, Map.of("base", new Fact(EUR, "100"))).outcome())
                .isEqualTo(Outcome.NOT_APPLICABLE);
    }

    private static DeclarativeRuleCalculator calculator() {
        return new DeclarativeRuleCalculator(Map.of("base", EUR), Set.of("EUR"));
    }

    private static String dsl(String rate) {
        return """
                {"schemaVersion":1,"parameters":[{"name":"rate","type":"RATIO","value":"%s"}],
                 "conditions":[{"literal":{"type":"BOOLEAN","value":true}}],"exemptions":[],
                 "formula":{"op":"MUL","args":[{"fact":"base"},{"parameter":"rate"}]}}
                """.formatted(rate);
    }
}
