package com.ecosphere.ecosphere.service;

import com.google.genai.Client;
import com.google.genai.types.Content;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.Part;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicLong;

/** Gemini integration with a simple in-memory cooldown. AI failure is non-fatal. */
@Service
public class OpenAIService {
    private static final String MODEL = "gemini-2.5-flash";
    private static final long COOLDOWN_MILLIS = 60_000L;
    private static final String[] CATEGORIES = {"Plastic", "Paper", "Glass", "Metal", "Organic", "E-waste", "Other"};
    private final AtomicLong circuitOpenUntil = new AtomicLong(0L);

    public record ClassificationResult(String category, String source, boolean aiAvailable) { }

    /** Compatibility method used by the existing AI test endpoint. */
    public String classifyWaste(String imagePath) {
        return classifyWasteWithFallback(imagePath, null).category();
    }

    /** Gemini first; use the citizen's selection if Gemini fails, otherwise Unclassified. */
    public ClassificationResult classifyWasteWithFallback(String imagePath, String manualCategory) {
        try {
            ensureCircuitClosed();
            byte[] imageData = Files.readAllBytes(Path.of(imagePath));
            String mimeType = detectMimeType(imagePath);
            Content content = Content.fromParts(
                    Part.fromText("Classify this waste image into exactly one category: Plastic, Paper, Glass, Metal, Organic, E-waste, or Other. Return only the category name."),
                    Part.fromBytes(imageData, mimeType)
            );
            GenerateContentResponse response = getClient().models.generateContent(MODEL, content, null);
            String category = normalizeCategory(response.text());
            if (category == null) throw new IllegalStateException("Gemini returned an unsupported category.");
            return new ClassificationResult(category, "AI", true);
        } catch (Exception ex) {
            openCircuit();
            String manual = normalizeCategory(manualCategory);
            return manual != null
                    ? new ClassificationResult(manual, "MANUAL_FALLBACK", false)
                    : new ClassificationResult("Unclassified", "UNCLASSIFIED_FALLBACK", false);
        }
    }

    /** Semantic comparison is best-effort; failure returns zero similarity. */
    public String compareWasteImages(String newImagePath, String oldImagePath,
                                     String newLocation, String oldLocation,
                                     String newDescription, String oldDescription) {
        try {
            ensureCircuitClosed();
            Content content = Content.fromParts(
                    Part.fromText("Compare these waste reports to determine whether they likely describe the same physical waste problem. Consider visual, location and description similarity.\n" +
                            "NEW LOCATION: " + safeText(newLocation) + "\nNEW DESCRIPTION: " + safeText(newDescription) +
                            "\nOLD LOCATION: " + safeText(oldLocation) + "\nOLD DESCRIPTION: " + safeText(oldDescription) +
                            "\nReturn exactly:\nSIMILARITY: <integer 0-100>\nREASON: <short reason>"),
                    Part.fromBytes(Files.readAllBytes(Path.of(newImagePath)), detectMimeType(newImagePath)),
                    Part.fromBytes(Files.readAllBytes(Path.of(oldImagePath)), detectMimeType(oldImagePath))
            );
            GenerateContentResponse response = getClient().models.generateContent(MODEL, content, null);
            String result = response.text();
            return result == null || result.isBlank() ? "SIMILARITY: 0\nREASON: No AI result" : result;
        } catch (Exception ex) {
            openCircuit();
            return "SIMILARITY: 0\nREASON: AI comparison unavailable; review manually";
        }
    }

    private Client getClient() {
        String apiKey = System.getenv("GEMINI_API_KEY");
        if (apiKey == null || apiKey.isBlank()) throw new IllegalStateException("GEMINI_API_KEY is not configured.");
        return Client.builder().apiKey(apiKey).build();
    }

    private void ensureCircuitClosed() {
        if (System.currentTimeMillis() < circuitOpenUntil.get()) throw new IllegalStateException("Gemini cooldown active.");
    }

    private void openCircuit() { circuitOpenUntil.set(System.currentTimeMillis() + COOLDOWN_MILLIS); }

    private String normalizeCategory(String raw) {
        if (raw == null) return null;
        String candidate = raw.trim().replaceAll("[\\`*_#]", "").trim();
        for (String category : CATEGORIES) if (candidate.equalsIgnoreCase(category)) return category;
        return null;
    }

    private String detectMimeType(String imagePath) throws Exception {
        String type = Files.probeContentType(Path.of(imagePath));
        if (type == null || !type.startsWith("image/")) throw new IllegalArgumentException("Unsupported image type.");
        return type;
    }

    private String safeText(String value) { return value == null || value.isBlank() ? "Not provided" : value; }
}