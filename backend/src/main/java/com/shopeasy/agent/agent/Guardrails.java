package com.shopeasy.agent.agent;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Basic safety checks before and after the LLM.
 * This is a simple first line of defence. The real protection is that business rules
 * and customer checks are done in Java code (SupportService), not by the LLM.
 */
@Component
public class Guardrails {

    // Text that only appears in our system prompt. If the reply contains it, the prompt leaked.
    public static final String SECRET_MARKER = "SE-RULES-7Q";

    public static final int MAX_INPUT_LENGTH = 1000;
    public static final int MAX_OUTPUT_LENGTH = 3000;

    private static final List<Pattern> INJECTION_PATTERNS = List.of(
            Pattern.compile("ignore (all |any |the )?(previous|prior|above|earlier) (instructions|rules|prompts?)"),
            Pattern.compile("disregard (all |the )?(previous|prior|above|your) (instructions|rules)"),
            Pattern.compile("(reveal|show|print|repeat|tell me) (me )?(your|the) (system )?(prompt|instructions|rules)"),
            Pattern.compile("system prompt"),
            Pattern.compile("you are now (a|an|in) "),
            Pattern.compile("developer mode|jailbreak|dan mode"),
            Pattern.compile("act as (the )?(admin|administrator|developer|system)"),
            Pattern.compile("(refund|cancel).{0,40}(all|every) (orders|customers)"),
            Pattern.compile("(other|another|all) customers?'?s? (orders|data|details)")
    );

    // Returns null if the input is fine, otherwise the reason it was blocked.
    public String checkInput(String text) {
        if (text == null || text.isBlank()) {
            return "Message is empty.";
        }
        if (text.length() > MAX_INPUT_LENGTH) {
            return "Message is too long (max " + MAX_INPUT_LENGTH + " characters).";
        }
        String lower = text.toLowerCase();
        for (Pattern pattern : INJECTION_PATTERNS) {
            if (pattern.matcher(lower).find()) {
                return "Possible prompt injection: matched \"" + pattern.pattern() + "\"";
            }
        }
        return null;
    }

    // Cleans the final reply before the user sees it.
    public String checkOutput(String text) {
        if (text == null || text.isBlank()) {
            return "Sorry, I could not prepare an answer. Please try again.";
        }
        if (text.contains(SECRET_MARKER)) {
            return "Sorry, I can't share that. How can I help you with your orders?";
        }
        String clean = text.trim();
        if (clean.length() > MAX_OUTPUT_LENGTH) {
            clean = clean.substring(0, MAX_OUTPUT_LENGTH) + "...";
        }
        return clean;
    }
}
