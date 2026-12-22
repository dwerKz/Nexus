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
                    "\\b(alert|alerts|notification|notifications|threshold|warning|anomaly|exceed|exceeded)\\b",
                    "You receive a real-time alert when a host crosses a detection-rule threshold (CPU, RAM, disk or API response time) or when repeated authentication failures are detected. An alert is a suspicious signal, not a confirmed attack."),
            Rule.of("incidents",
                    "\\b(incident|incidents|investigation|investigating|resolved|false positive)\\b",
                    "Incidents are opened automatically from correlated security events. An administrator can mark them as OPEN, INVESTIGATING, RESOLVED or FALSE_POSITIVE, and every status change is kept in the incident history."),
            Rule.of("metrics",
                    "\\b(metric|metrics|cpu|ram|disk|latency|chart|graph|history|dashboard)\\b",
                    "Open the dashboard to see the latest CPU, RAM, disk, network and API response-time metrics of every monitored host, together with the active alerts and incidents."),
            Rule.of("hosts",
                    "\\b(host|hosts|server|servers|monitoring|agent)\\b",
                    "Monitored hosts are registered by an administrator, who can also enable or disable monitoring for each host. A host is shown as OFFLINE when it stops sending data."),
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
                    "Hello! I'm the support assistant of NEXUS. Ask me about hosts, metrics, alerts, incidents or your password. Anything I cannot answer is sent to an administrator."),
            Rule.of("help",
                    "\\b(help|support|assistance|what can you do|how does this work|how do i|how to|instructions)\\b",
                    "I can answer questions about hosts, metrics, alerts, incidents, passwords and how to reach an administrator. Try: 'How do I see my CPU metrics?'")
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
