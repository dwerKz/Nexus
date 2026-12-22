package ro.tuc.ds2026.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

class RuleEngineTest {
    private final RuleEngine engine = new RuleEngine();

    private String rule(String text) {
        return engine.matchRule(text).map(RuleEngine.Rule::name).orElse(null);
    }

    @Test
    void hasExactlyTenRules() {
        assertEquals(10, engine.rules().size());
    }

    @Test
    void everyRuleHasAResponse() {
        engine.rules().forEach(rule -> assertTrue(!rule.response().isBlank()));
    }

    @Test
    void greetingsAreRecognised() {
        assertEquals("greeting", rule("Hello"));
        assertEquals("greeting", rule("hey there"));
        assertEquals("greeting", rule("Good morning!"));
    }

    @Test
    void wordsInsideOtherWordsDoNotMatch() {
        assertEquals(null, rule("this is something else entirely"));
    }

    @Test
    void passwordQuestionsAreAnswered() {
        assertEquals("password", rule("I forgot my password"));
        assertEquals("password", rule("I cannot log in"));
    }

    @Test
    void metricAndHostQuestionsAreAnswered() {
        assertEquals("metrics", rule("How do I see my CPU usage?"));
        assertEquals("metrics", rule("where is the latency chart"));
        assertEquals("hosts", rule("which servers are monitored"));
    }

    @Test
    void alertQuestionsAreAnswered() {
        assertEquals("alerts", rule("Why did I get a notification?"));
        assertEquals("alerts", rule("what is the threshold"));
    }

    @Test
    void generalQuestionsAreAnswered() {
        assertEquals("incidents", rule("what is an incident"));
        assertEquals("contact", rule("what is your email"));
        assertEquals("contact", rule("I want to talk to the administrator"));
        assertEquals("contact", rule("admin"));
        assertEquals("thanks", rule("thanks a lot"));
        assertEquals("bye", rule("ok bye"));
        assertEquals("help", rule("I need help"));
    }

    @Test
    void specificRulesWinOverGreetings() {
        assertEquals("password", rule("Hello, I forgot my password"));
        assertEquals("metrics", rule("hi, how do I see my cpu chart"));
    }

    @Test
    void unknownQuestionsAreNotMatched() {
        assertEquals(Optional.empty(), engine.matchRule("what is the capital of France"));
        assertEquals(Optional.empty(), engine.matchRule("   "));
        assertEquals(Optional.empty(), engine.matchRule(null));
    }
}
