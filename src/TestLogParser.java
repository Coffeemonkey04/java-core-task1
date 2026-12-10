import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class TestLogParser {

    private final List<String> errors = new ArrayList<>();

    public List<TestResult> parse(List<String> lines) {
        errors.clear();
        Map<String, TestResult> validResults = new LinkedHashMap<>();

        for (String line : lines) {
            if (line == null || line.isBlank()) {
                continue;
            }

            // проверка на разделитель, чтобы далее суметь классифицировать ошибки
            List<String> lineErrors = new ArrayList<>();
            String[] parts = line.split("\\|");
            if (parts.length != 3) {
                lineErrors.add("неверный формат (ожидалось 3 поля через '|')");
                parts = line.split("[^a-zA-Z0-9_-]+");
                if (parts.length != 3) {
                    errors.add(line + " - " + String.join(", ", lineErrors));
                    continue;
                }
            }

            String name = parts[0].trim();
            if (name.isEmpty()) {
                lineErrors.add("пустое имя теста");
            }

            Status status = null;
            try {
                status = Status.valueOf(parts[1].trim());
            } catch (IllegalArgumentException e) {
                lineErrors.add("неизвестный статус: " + parts[1].trim());
            }

            long durationMs = 0;
            try {
                durationMs = Long.parseLong(parts[2].trim());
                if (durationMs < 0) {
                    lineErrors.add("отрицательная длительность: " + durationMs);
                }
            } catch (NumberFormatException e) {
                lineErrors.add("не число в длительности");
            }

            if (!lineErrors.isEmpty()) {
                errors.add(line + " — " + String.join(", ", lineErrors));
                continue;
            }

            validResults.put(name, new TestResult(name, status, durationMs));
        }

        return new ArrayList<>(validResults.values());
    }

    public Optional<TestResult> firstFailed(List<TestResult> results) {
        return results.stream()
                .filter(r -> r.status() == Status.FAILED)
                .findFirst();
    }

    public List<String> getErrors() {
        return Collections.unmodifiableList(errors);
    }

    public static void main(String[] args) {
        TestLogParser parser = new TestLogParser();

        try (BufferedReader reader = Files.newBufferedReader(Path.of("run.log"))) {
            List<String> lines = reader.lines().toList();
            List<TestResult> results = parser.parse(lines);

            System.out.println("Результаты:");
            for (TestResult result: results) {
                System.out.println("  " + result.name() + " - " + result.status() + " (" + result.durationMs() + ")");
            }

            System.out.println("Битые строки:");
            for (String error: parser.getErrors()) {
                System.out.println("  " + error);
            }

            System.out.print("Первый упавший: ");
            Optional<TestResult> failed = parser.firstFailed(results);
            failed.ifPresentOrElse(
                    r -> System.out.println(r.name() + " - " + r.status() + " (" + r.durationMs() + ")"),
                    () -> System.out.println("Упадений нет")
            );

        } catch (IOException e) {
            throw new RuntimeException("Ошибка при чтении файла run.log", e);
        }
    }
}
