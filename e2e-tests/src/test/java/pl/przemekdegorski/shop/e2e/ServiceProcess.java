package pl.przemekdegorski.shop.e2e;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * One service of the platform running as a separate JVM process, started from its executable jar.
 * The output goes to {@code target/e2e-logs/<module>.log}, which is the first place to look when a test fails.
 */
final class ServiceProcess implements AutoCloseable {

    private static final HttpClient HTTP = HttpClient.newHttpClient();

    private final String module;
    private final int port;
    private final Process process;
    private final Path logFile;

    private ServiceProcess(String module, int port, Process process, Path logFile) {
        this.module = module;
        this.port = port;
        this.process = process;
        this.logFile = logFile;
    }

    /**
     * Starts the service. Spring Boot reads {@code --key=value} arguments as configuration properties,
     * so they override the values from the service's own application.yml.
     */
    static ServiceProcess start(String module, int port, Map<String, String> properties) throws IOException {
        Path jar = findJar(module);
        Path logFile = Path.of("target", "e2e-logs", module + ".log");
        Files.createDirectories(logFile.getParent());

        List<String> command = new ArrayList<>();
        command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        command.add("-Xmx384m");
        command.add("-jar");
        command.add(jar.toString());
        command.add("--server.port=" + port);
        properties.forEach((key, value) -> command.add("--" + key + "=" + value));

        Process process = new ProcessBuilder(command)
                .redirectErrorStream(true)
                .redirectOutput(logFile.toFile())
                .start();
        return new ServiceProcess(module, port, process, logFile);
    }

    int port() {
        return port;
    }

    /**
     * Waits until /actuator/health answers UP. Fails fast when the process has died.
     */
    void waitUntilHealthy(Duration timeout) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            if (!process.isAlive()) {
                throw new IllegalStateException(module + " exited with code " + process.exitValue()
                        + ". Last log lines:\n" + tailOfLog());
            }
            if (isHealthy()) {
                return;
            }
            Thread.sleep(1000);
        }
        throw new IllegalStateException(module + " did not become healthy in " + timeout
                + ". Last log lines:\n" + tailOfLog());
    }

    private boolean isHealthy() {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/actuator/health"))
                    .timeout(Duration.ofSeconds(3))
                    .build();
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            return response.statusCode() == 200 && response.body().contains("\"status\":\"UP\"");
        } catch (IOException e) {
            return false; // not listening yet
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private String tailOfLog() {
        try {
            List<String> lines = Files.readAllLines(logFile);
            return String.join("\n", lines.subList(Math.max(0, lines.size() - 40), lines.size()));
        } catch (IOException e) {
            return "(log file cannot be read: " + e.getMessage() + ")";
        }
    }

    @Override
    public void close() {
        process.destroy();
        try {
            if (!process.waitFor(15, java.util.concurrent.TimeUnit.SECONDS)) {
                process.destroyForcibly();
            }
        } catch (InterruptedException e) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
        }
    }

    private static Path findJar(String module) throws IOException {
        Path moduleDir = Stream.of(Path.of("..", module), Path.of(module))
                .filter(Files::isDirectory)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Cannot find the directory of module " + module));
        Path target = moduleDir.resolve("target");
        if (!Files.isDirectory(target)) {
            throw new IllegalStateException("Module " + module + " is not built (" + target.toAbsolutePath()
                    + " is missing). Run 'mvn package' first, or 'mvn verify' from the main directory.");
        }
        try (Stream<Path> files = Files.list(target)) {
            return files
                    .filter(file -> file.getFileName().toString().matches(module + "-.*\\.jar"))
                    .filter(file -> !file.getFileName().toString().endsWith("-sources.jar"))
                    .filter(file -> !file.getFileName().toString().endsWith("-javadoc.jar"))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("No jar of " + module + " in "
                            + target.toAbsolutePath() + ". Run 'mvn package' first."));
        }
    }
}
