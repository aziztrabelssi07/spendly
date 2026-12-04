package com.spendly.spendlyapi.service;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class OnnxCategoryService {

    private static final String MODEL_PATH = "/ml/expense_category.onnx";
    private static final String LABELS_PATH = "/ml/labels.json";

    private static final Set<String> ALLOWED = Set.of(
            "GROCERIES", "RESTAURANT", "TRANSPORT", "HEALTH", "SHOPPING",
            "HOME", "BILLS", "ENTERTAINMENT", "EDUCATION", "OTHER"
    );

    private final OrtEnvironment env = OrtEnvironment.getEnvironment();

    private OrtSession session;
    private List<String> labels = List.of();
    private String inputName;
    private String probabilityName;

    @PostConstruct
    public void init() throws Exception {
        byte[] modelBytes;

        try (InputStream in = getClass().getResourceAsStream(MODEL_PATH)) {
            if (in == null) {
                throw new IllegalStateException("Missing model resource: " + MODEL_PATH);
            }
            modelBytes = in.readAllBytes();
        }

        byte[] labelsBytes;

        try (InputStream in = getClass().getResourceAsStream(LABELS_PATH)) {
            if (in == null) {
                throw new IllegalStateException("Missing labels resource: " + LABELS_PATH);
            }
            labelsBytes = in.readAllBytes();
        }

        labels = parseLabels(labelsBytes);

        session = env.createSession(modelBytes, new OrtSession.SessionOptions());

        inputName = session.getInputNames().iterator().next();

        probabilityName = session.getOutputNames().stream()
                .filter(name -> name.toLowerCase(Locale.ROOT).contains("prob"))
                .findFirst()
                .orElse(null);
    }

    public CategoryPrediction predict(String text) {
        if (text == null || text.isBlank()) {
            return new CategoryPrediction("OTHER", 0.0);
        }

        try (
                OnnxTensor input = OnnxTensor.createTensor(
                        env,
                        new String[]{text},
                        new long[]{1}
                );
                OrtSession.Result result = session.run(Map.of(inputName, input))
        ) {
            OnnxTensor probabilitiesTensor;

            if (probabilityName != null) {
                probabilitiesTensor = (OnnxTensor) result
                        .get(probabilityName)
                        .orElseThrow();
            } else {
                probabilitiesTensor = (OnnxTensor) result.get(1);
            }

            float[] probabilities = firstFloatArray(probabilitiesTensor.getValue());

            int best = argMax(probabilities);

            String category = best < labels.size() ? labels.get(best) : "OTHER";

            return new CategoryPrediction(
                    normalize(category),
                    probabilities.length > 0 ? probabilities[best] : 0.0
            );
        } catch (Exception e) {
            return new CategoryPrediction("OTHER", 0.0);
        }
    }

    private static List<String> parseLabels(byte[] bytes) {
        String json = new String(bytes, StandardCharsets.UTF_8).trim();

        int start = json.indexOf('[');
        int end = json.lastIndexOf(']');

        if (start < 0 || end <= start) {
            throw new IllegalStateException("Invalid labels.json format");
        }

        String inside = json.substring(start + 1, end).trim();

        List<String> result = new ArrayList<>();

        if (inside.isEmpty()) {
            return result;
        }

        for (String part : inside.split(",")) {
            String label = part
                    .trim()
                    .replace("\"", "")
                    .trim()
                    .toUpperCase(Locale.ROOT);

            if (!label.isEmpty()) {
                result.add(label);
            }
        }

        return result;
    }

    private static int argMax(float[] values) {
        if (values == null || values.length == 0) {
            return 0;
        }

        int best = 0;
        for (int i = 1; i < values.length; i++) {
            if (values[i] > values[best]) {
                best = i;
            }
        }
        return best;
    }

    private static float[] firstFloatArray(Object value) {
        if (value instanceof float[][]) {
            return ((float[][]) value)[0];
        }
        if (value instanceof float[]) {
            return (float[]) value;
        }
        return new float[0];
    }

    private static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return "OTHER";
        }

        String code = value.trim().toUpperCase(Locale.ROOT);

        return ALLOWED.contains(code) ? code : "OTHER";
    }

    public record CategoryPrediction(String category, double confidence) {}
}