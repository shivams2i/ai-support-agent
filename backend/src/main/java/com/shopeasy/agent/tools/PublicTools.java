package com.shopeasy.agent.tools;

import com.shopeasy.agent.entity.Policy;
import com.shopeasy.agent.entity.Product;
import com.shopeasy.agent.repository.PolicyRepository;
import com.shopeasy.agent.repository.ProductRepository;
import com.shopeasy.agent.service.ToolException;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Read-only tools that need no customer login.
 * These are used by our agent AND exposed to other AI apps through the MCP server.
 */
@Component
public class PublicTools {

    private final PolicyRepository policyRepository;
    private final ProductRepository productRepository;

    public PublicTools(PolicyRepository policyRepository, ProductRepository productRepository) {
        this.policyRepository = policyRepository;
        this.productRepository = productRepository;
    }

    @Tool(name = "search_policy",
            description = "Search ShopEasy store policies (returns, refunds, replacements, cancellation, shipping, warranty). "
                    + "Use short keywords. If nothing useful comes back, try different keywords.")
    public Map<String, Object> searchPolicy(@ToolParam(description = "Keywords, for example 'damaged item refund'") String query) {
        if (query == null || query.isBlank()) {
            throw new ToolException("query must not be empty");
        }
        String[] words = query.toLowerCase().split("\\W+");

        // Simple keyword scoring: count how many query words appear in each policy.
        List<Map<String, Object>> matches = new ArrayList<>();
        for (Policy policy : policyRepository.findAll()) {
            String text = (policy.getTitle() + " " + policy.getKeywords() + " " + policy.getContent()).toLowerCase();
            int score = 0;
            for (String word : words) {
                if (word.length() > 2 && text.contains(word)) {
                    score++;
                }
            }
            if (score > 0) {
                Map<String, Object> match = new LinkedHashMap<>();
                match.put("title", policy.getTitle());
                match.put("content", policy.getContent());
                match.put("score", score);
                matches.add(match);
            }
        }
        matches.sort((a, b) -> (int) b.get("score") - (int) a.get("score"));

        Map<String, Object> result = new LinkedHashMap<>();
        if (matches.isEmpty()) {
            result.put("found", false);
            result.put("hint", "No policy matched. Try words like: return, refund, damaged, replacement, cancel, shipping, warranty.");
        } else {
            result.put("found", true);
            result.put("policies", matches.subList(0, Math.min(2, matches.size())));
        }
        return result;
    }

    @Tool(name = "check_stock", description = "Check how many units of a product are in stock. Needed before offering a replacement.")
    public Map<String, Object> checkStock(@ToolParam(description = "Product id") Long productId) {
        if (productId == null) {
            throw new ToolException("productId is required");
        }
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ToolException("Product " + productId + " not found."));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("productId", product.getId());
        result.put("name", product.getName());
        result.put("stock", product.getStock());
        result.put("inStock", product.getStock() > 0);
        return result;
    }
}
