package ro.tuc.ds2026.services;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

@Component
public class RuleEngine {

    public record Rule(String name, Pattern pattern, String response) {

        static Rule of(String name, String regex, String response) {
            return new Rule(name, Pattern.compile(regex, Pattern.CASE_INSENSITIVE), response);
        }
    }

    private final List<Rule> rules = List.of(
            Rule.of("password",
                    "\\b(password|passwords|forgot|forgotten|reset|login|log in|sign in)\\b",
                    "Passwords can only be changed by an administrator. Describe the problem here and an administrator will help you."),
            Rule.of("alerts",
                    "\\b(alert|alerts|notification|notifications|overconsumption|exceed|exceeded|threshold|warning|limit|maximum)\\b",
                    "You receive a real-time alert when a device uses more energy in one hour than its maximum value. The maximum is set by an administrator for each device."),
            Rule.of("consumption",
                    "\\b(consumption|energy|kwh|usage|chart|graph|history|calendar)\\b",
                    "Open your dashboard, pick a day in the calendar and, optionally, a device. The chart shows your energy consumption in kWh for every hour of that day."),
            Rule.of("devices",
                    "\\b(device|devices|meter|meters|sensor|sensors)\\b",
                    "Your devices are listed on the dashboard under 'My devices'. Devices are created and assigned to you by an administrator."),
            Rule.of("price",
                    "\\b(price|prices|cost|bill|billing|tariff|invoice|payment)\\b",
                    "The application shows energy in kWh. Prices, tariffs and invoices are issued by your energy provider and are not part of this system."),
            Rule.of("contact",
                    "\\b(contact|phone|email|admin|administrator)\\b",
                    "Every message you write here is also sent to the administrators. They answer in this chat during working hours (Monday to Friday, 09:00-17:00)."),
            Rule.of("thanks",
                    "\\b(thanks|thank you|thx)\\b",
                    "You're welcome! Is there anything else I can help you with?"),
            Rule.of("bye",
                    "\\b(bye|goodbye|see you|good night)\\b",
                    "Goodbye! Write here whenever you need help."),
            Rule.of("greeting",
                    "\\b(hello|hi|hey|greetings|good morning|good afternoon|good evening)\\b",
                    "Hello! I'm the support assistant of the Energy Management System. Ask me about your devices, consumption, alerts or your password. Anything I cannot answer is sent to an administrator."),
            Rule.of("help",
                    "\\b(help|support|assistance|what can you do|how does this work|how do i|how to|instructions)\\b",
                    "I can answer questions about your devices, energy consumption, alerts, passwords and how to reach an administrator. Try: 'How do I see my consumption?'")
    );

    public List<Rule> rules() {
        return rules;
    }

    public Optional<Rule> matchRule(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        String normalized = text.toLowerCase(Locale.ROOT);
        for (Rule rule : rules) {
            if (rule.pattern().matcher(normalized).find()) {
                return Optional.of(rule);
            }
        }
        return Optional.empty();
    }

    public Optional<String> match(String text) {
        return matchRule(text).map(Rule::response);
    }
}
