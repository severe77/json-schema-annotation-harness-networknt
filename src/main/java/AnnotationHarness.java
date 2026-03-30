import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.networknt.schema.InputFormat;
import com.networknt.schema.OutputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import com.networknt.schema.output.OutputUnit;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class AnnotationHarness {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Path DEFAULT_SUITE_DIR = Paths.get("JSON-Schema-Test-Suite", "annotations", "tests");
    private static final String DEFAULT_DIALECT_URI = "https://json-schema.org/draft/2020-12/schema";
    private static final int DEFAULT_RELEASE = 2020;

    private AnnotationHarness() {
    }

    public static void main(String[] args) throws Exception {
        String fileArg = null;
        for (String arg : args) {
            if (!arg.startsWith("--")) {
                fileArg = arg;
                break;
            }
        }

        Summary summary = new Summary();
        List<Path> files = resolveFiles(fileArg);

        System.out.println("running annotation tests...");
        for (Path file : files) {
            runFile(file, summary);
        }

        System.out.println();
        System.out.println("final result");
        System.out.println("files: " + summary.files);
        System.out.println("cases: " + summary.cases);
        System.out.println("tests: " + summary.tests);
        System.out.println("pass: " + summary.passed);
        System.out.println("fail: " + summary.failed);
        System.out.println("compile errors: " + summary.compileErrors);
        System.out.println("runtime errors: " + summary.runtimeErrors);
    }

    private static List<Path> resolveFiles(String fileArg) throws IOException {
        if (fileArg == null) {
            List<Path> files = new ArrayList<>();
            try (var stream = Files.list(DEFAULT_SUITE_DIR)) {
                stream.filter(path -> path.getFileName().toString().endsWith(".json"))
                        .sorted()
                        .forEach(files::add);
            }
            return files;
        }

        Path requested = Paths.get(fileArg);
        if (Files.exists(requested)) {
            return List.of(requested);
        }

        Path suiteRelative = DEFAULT_SUITE_DIR.resolve(fileArg);
        if (Files.exists(suiteRelative)) {
            return List.of(suiteRelative);
        }

        throw new IllegalArgumentException("suite file not found: " + fileArg);
    }

    private static void runFile(Path file, Summary summary) throws Exception {
        summary.files++;
        FileSummary fileSummary = new FileSummary();
        JsonNode document = MAPPER.readTree(Files.readString(file));
        JsonNode suite = document.path("suite");
        String displayName = "annotations/" + file.getFileName();

        System.out.println();
        System.out.println("--- " + displayName + " ---");

        if (!suite.isArray()) {
            throw new IllegalArgumentException("suite must be an array in " + file);
        }

        int caseIndex = 0;
        for (JsonNode testCase : suite) {
            summary.cases++;
            caseIndex++;
            if (!isCompatible(testCase.path("compatibility").asText(null))) {
                continue;
            }
            runCase(file, caseIndex, testCase, summary, fileSummary);
        }

        System.out.println("result: " + fileSummary.passed + "/" + fileSummary.tests + " passed | fail: " + fileSummary.failed);
    }

    private static void runCase(Path file, int caseIndex, JsonNode testCase, Summary summary, FileSummary fileSummary) throws Exception {
        JsonNode schemaNode = injectDialect(testCase.path("schema").deepCopy());
        String rootSchemaUri = "https://annotation-harness.local/" + file.getFileName() + "/suite/" + caseIndex + "/schema";

        Map<String, String> schemaSources = new LinkedHashMap<>();
        schemaSources.put(rootSchemaUri, MAPPER.writeValueAsString(schemaNode));
        Map<String, String> idPointerMap = collectIdPointerMap(schemaNode, rootSchemaUri);

        JsonNode externalSchemas = testCase.path("externalSchemas");
        if (externalSchemas.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> iterator = externalSchemas.fields();
            while (iterator.hasNext()) {
                Map.Entry<String, JsonNode> entry = iterator.next();
                JsonNode externalSchema = injectDialect(entry.getValue().deepCopy());
                schemaSources.put(entry.getKey(), MAPPER.writeValueAsString(externalSchema));
                idPointerMap.putAll(collectIdPointerMap(externalSchema, entry.getKey()));
            }
        }

        Schema schema;
        try {
            SchemaRegistry registry = SchemaRegistry.withDefaultDialect(
                    SpecificationVersion.DRAFT_2020_12,
                    builder -> builder.schemas(schemaSources)
            );
            schema = registry.getSchema(SchemaLocation.of(rootSchemaUri));
        } catch (Exception exception) {
            summary.compileErrors++;
            fileSummary.compileErrors++;
            System.out.println("compile error | " + testCase.path("description").asText("no description"));
            return;
        }

        JsonNode tests = testCase.path("tests");
        if (!tests.isArray()) {
            return;
        }

        for (JsonNode test : tests) {
            runTest(schema, rootSchemaUri, idPointerMap, testCase.path("description").asText("no description"), test, summary, fileSummary);
        }
    }

    private static void runTest(
            Schema schema,
            String rootSchemaUri,
            Map<String, String> idPointerMap,
            String fallbackDescription,
            JsonNode test,
            Summary summary,
            FileSummary fileSummary
    ) {
        summary.tests++;
        fileSummary.tests++;

        String description = test.path("description").asText(fallbackDescription);
        try {
            JsonNode instance = test.path("instance");
            OutputUnit output = schema.validate(
                    MAPPER.writeValueAsString(instance),
                    InputFormat.JSON,
                    OutputFormat.HIERARCHICAL,
                    executionContext -> executionContext.executionConfig(config -> config
                            .annotationCollectionEnabled(true)
                            .annotationCollectionFilter(keyword -> true)
                    )
            );

            JsonNode outputNode = MAPPER.valueToTree(output);
            Map<String, ObjectNode> actualAnnotations = new LinkedHashMap<>();
            collectAnnotations(outputNode, rootSchemaUri, idPointerMap, actualAnnotations);

            List<Mismatch> mismatches = collectMismatches(test.path("assertions"), actualAnnotations);
            if (mismatches.isEmpty()) {
                summary.passed++;
                fileSummary.passed++;
                System.out.println("PASS: " + description);
            } else {
                summary.failed++;
                fileSummary.failed++;
                System.out.println("FAIL: " + description);
                for (Mismatch mismatch : mismatches) {
                    System.out.println("  assertion: keyword=" + mismatch.keyword + " at location=" + mismatch.location);
                    System.out.println("  expected: " + formatJson(mismatch.expected));
                    System.out.println("  actual: " + formatJson(mismatch.actual));
                }
            }
        } catch (Exception exception) {
            summary.runtimeErrors++;
            fileSummary.runtimeErrors++;
            System.out.println("runtime error | " + description);
            System.out.println("  message: " + exception.getMessage());
        }
    }

    private static void collectAnnotations(
            JsonNode node,
            String rootSchemaUri,
            Map<String, String> idPointerMap,
            Map<String, ObjectNode> annotations
    ) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return;
        }

        if (node.isObject()) {
            JsonNode annotation = node.get("annotation");
            JsonNode annotationsNode = node.get("annotations");
            JsonNode schemaLocation = firstText(node, "schemaLocation", "keywordLocation", "absoluteKeywordLocation");
            JsonNode instanceLocation = firstText(node, "instanceLocation", "instancePath");
            if (annotation != null && schemaLocation != null && instanceLocation != null) {
                String keywordLocation = schemaLocation.asText();
                String keyword = extractKeyword(keywordLocation);
                String normalizedSchemaLocation = normalizeSchemaLocation(keywordLocation, keyword, rootSchemaUri, idPointerMap);
                String normalizedInstanceLocation = normalizeInstanceLocation(instanceLocation.asText());
                String key = annotationKey(normalizedInstanceLocation, keyword);

                ObjectNode bucket = annotations.computeIfAbsent(key, unused -> MAPPER.createObjectNode());
                bucket.set(normalizedSchemaLocation, annotation);
            }

            if (annotationsNode != null && annotationsNode.isObject() && schemaLocation != null && instanceLocation != null) {
                Iterator<Map.Entry<String, JsonNode>> annotationFields = annotationsNode.fields();
                while (annotationFields.hasNext()) {
                    Map.Entry<String, JsonNode> annotationField = annotationFields.next();
                    String keyword = annotationField.getKey();
                    String normalizedSchemaLocation = normalizeSchemaLocation(schemaLocation.asText(), keyword, rootSchemaUri, idPointerMap);
                    String normalizedInstanceLocation = normalizeInstanceLocation(instanceLocation.asText());
                    String key = annotationKey(normalizedInstanceLocation, keyword);

                    ObjectNode bucket = annotations.computeIfAbsent(key, unused -> MAPPER.createObjectNode());
                    bucket.set(normalizedSchemaLocation, annotationField.getValue());
                }
            }

            Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> field = fields.next();
                collectAnnotations(field.getValue(), rootSchemaUri, idPointerMap, annotations);
            }
            return;
        }

        if (node.isArray()) {
            for (JsonNode element : node) {
                collectAnnotations(element, rootSchemaUri, idPointerMap, annotations);
            }
        }
    }

    private static JsonNode firstText(JsonNode node, String... fieldNames) {
        for (String fieldName : fieldNames) {
            JsonNode value = node.get(fieldName);
            if (value != null && value.isTextual()) {
                return value;
            }
        }
        return null;
    }

    private static List<Mismatch> collectMismatches(JsonNode assertions, Map<String, ObjectNode> actualAnnotations) {
        if (!assertions.isArray()) {
            return Collections.emptyList();
        }

        List<Mismatch> mismatches = new ArrayList<>();
        for (JsonNode assertion : assertions) {
            String location = assertion.path("location").asText("");
            String keyword = assertion.path("keyword").asText("");
            JsonNode expected = assertion.path("expected");
            ObjectNode actual = actualAnnotations.getOrDefault(annotationKey(location, keyword), MAPPER.createObjectNode());
            if (!actual.equals(expected)) {
                mismatches.add(new Mismatch(location, keyword, expected, actual));
            }
        }
        return mismatches;
    }

    private static String formatJson(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return "missing";
        }
        return node.toPrettyString();
    }

    private static String annotationKey(String location, String keyword) {
        return location + "\u0000" + keyword;
    }

    private static boolean isCompatible(String compatibility) {
        if (compatibility == null || compatibility.isBlank()) {
            return true;
        }

        String[] constraints = compatibility.split(",");
        for (String rawConstraint : constraints) {
            String constraint = rawConstraint.trim();
            if (constraint.isEmpty()) {
                continue;
            }

            if (constraint.startsWith("<=")) {
                int maximum = Integer.parseInt(constraint.substring(2));
                if (DEFAULT_RELEASE > maximum) {
                    return false;
                }
                continue;
            }

            if (constraint.startsWith("=")) {
                int exact = Integer.parseInt(constraint.substring(1));
                if (DEFAULT_RELEASE != exact) {
                    return false;
                }
                continue;
            }

            int minimum = Integer.parseInt(constraint);
            if (DEFAULT_RELEASE < minimum) {
                return false;
            }
        }

        return true;
    }

    private static JsonNode injectDialect(JsonNode schemaNode) {
        if (!(schemaNode instanceof ObjectNode objectNode)) {
            return schemaNode;
        }
        if (!objectNode.has("$schema")) {
            objectNode.put("$schema", DEFAULT_DIALECT_URI);
        }
        return objectNode;
    }

    private static String normalizeInstanceLocation(String location) {
        if (location == null || location.isBlank() || "#".equals(location)) {
            return "";
        }
        if (location.startsWith("#")) {
            return location.substring(1);
        }
        return location;
    }

    private static String extractKeyword(String keywordLocation) {
        int hashIndex = keywordLocation.indexOf('#');
        String fragment = hashIndex >= 0 ? keywordLocation.substring(hashIndex + 1) : keywordLocation;
        if (fragment.startsWith("/")) {
            int lastSlash = fragment.lastIndexOf('/');
            return decodePointerToken(fragment.substring(lastSlash + 1));
        }
        int lastSlash = keywordLocation.lastIndexOf('/');
        if (lastSlash >= 0 && lastSlash + 1 < keywordLocation.length()) {
            return decodePointerToken(keywordLocation.substring(lastSlash + 1));
        }
        return keywordLocation;
    }

    private static String normalizeSchemaLocation(String keywordLocation, String keyword, String rootSchemaUri) {
        return normalizeSchemaLocation(keywordLocation, keyword, rootSchemaUri, Collections.emptyMap());
    }

    private static String normalizeSchemaLocation(
            String keywordLocation,
            String keyword,
            String rootSchemaUri,
            Map<String, String> idPointerMap
    ) {
        try {
            URI root = new URI(rootSchemaUri);
            URI keywordUri = new URI(keywordLocation);
            String rootDocument = stripFragment(root);
            String keywordDocument = stripFragment(keywordUri);
            String fragment = keywordUri.getRawFragment();
            String normalizedFragment = normalizeFragment(fragment, keyword);

            String pointerPrefix = idPointerMap.get(keywordDocument);
            if (pointerPrefix != null && !Objects.equals(rootDocument, keywordDocument)) {
                if ("#".equals(normalizedFragment)) {
                    return pointerPrefix;
                }
                if (normalizedFragment.startsWith("#/")) {
                    return "#".equals(pointerPrefix)
                            ? normalizedFragment
                            : pointerPrefix + normalizedFragment.substring(1);
                }
            }

            if (Objects.equals(rootDocument, keywordDocument)) {
                return normalizedFragment;
            }

            return keywordDocument + normalizedFragment;
        } catch (URISyntaxException exception) {
            return keywordLocation;
        }
    }

    private static String normalizeFragment(String fragment, String keyword) {
        if (fragment == null || fragment.isEmpty()) {
            return "#";
        }
        if (!fragment.startsWith("/")) {
            return "#" + fragment;
        }

        String[] segments = fragment.substring(1).split("/");
        if (segments.length > 0 && keyword.equals(decodePointerToken(segments[segments.length - 1]))) {
            if (segments.length == 1) {
                return "#";
            }

            StringBuilder builder = new StringBuilder("#");
            for (int i = 0; i < segments.length - 1; i++) {
                builder.append('/').append(segments[i]);
            }
            return builder.toString();
        }

        return "#" + fragment;
    }

    private static String stripFragment(URI uri) {
        try {
            return new URI(uri.getScheme(), uri.getAuthority(), uri.getPath(), uri.getQuery(), null).toString();
        } catch (URISyntaxException exception) {
            return uri.toString();
        }
    }

    private static String decodePointerToken(String token) {
        return token.replace("~1", "/").replace("~0", "~");
    }

    private static Map<String, String> collectIdPointerMap(JsonNode schemaNode, String baseUri) {
        Map<String, String> pointers = new LinkedHashMap<>();
        pointers.put(stripFragment(URI.create(baseUri)), "#");
        collectIdPointerMap(schemaNode, baseUri, "", pointers);
        return pointers;
    }

    private static void collectIdPointerMap(JsonNode node, String currentBaseUri, String pointer, Map<String, String> pointers) {
        if (node == null || !node.isContainerNode()) {
            return;
        }

        String nextBaseUri = currentBaseUri;
        if (node.isObject()) {
            JsonNode idNode = node.get("$id");
            if (idNode != null && idNode.isTextual()) {
                try {
                    String resolved = URI.create(currentBaseUri).resolve(idNode.asText()).toString();
                    nextBaseUri = stripFragment(URI.create(resolved));
                    pointers.put(nextBaseUri, pointer.isEmpty() ? "#" : "#" + pointer);
                } catch (Exception ignored) {
                }
            }

            Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> field = fields.next();
                if ("$id".equals(field.getKey())) {
                    continue;
                }
                collectIdPointerMap(field.getValue(), nextBaseUri, joinPointer(pointer, field.getKey()), pointers);
            }
            return;
        }

        for (int index = 0; index < node.size(); index++) {
            collectIdPointerMap(node.get(index), nextBaseUri, joinPointer(pointer, Integer.toString(index)), pointers);
        }
    }

    private static String joinPointer(String pointer, String segment) {
        String escaped = segment.replace("~", "~0").replace("/", "~1");
        String encoded;
        try {
            encoded = new URI(null, null, escaped, null).getRawPath();
        } catch (URISyntaxException exception) {
            encoded = escaped;
        }
        return pointer + "/" + encoded;
    }

    private static final class Summary {
        private int files;
        private int cases;
        private int tests;
        private int passed;
        private int failed;
        private int compileErrors;
        private int runtimeErrors;
    }

    private static final class FileSummary {
        private int tests;
        private int passed;
        private int failed;
        private int compileErrors;
        private int runtimeErrors;
    }

    private record Mismatch(String location, String keyword, JsonNode expected, JsonNode actual) {
    }
}
