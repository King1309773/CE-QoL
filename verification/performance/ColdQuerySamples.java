import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedStackTrace;
import jdk.jfr.consumer.RecordingFile;

/** Streams only the selected render-thread samples instead of exporting the entire recording. */
class ColdQuerySamples {
    private record Window(String name, Instant start, Instant dispatchEnd, Instant end) {}

    public static void main(String[] args) throws Exception {
        if (args.length < 5 || (args.length - 1) % 4 != 0) {
            throw new IllegalArgumentException("Expected JFR file and one or more name/start/dispatch-end/end windows");
        }
        List<Window> windows = new ArrayList<>();
        for (int i = 1; i < args.length; i += 4) {
            windows.add(new Window(args[i], Instant.parse(args[i + 1]),
                    Instant.parse(args[i + 2]), Instant.parse(args[i + 3])));
        }
        try (RecordingFile recording = new RecordingFile(Path.of(args[0]))) {
            while (recording.hasMoreEvents()) {
                RecordedEvent event = recording.readEvent();
                if (!"jdk.ExecutionSample".equals(event.getEventType().getName())) continue;
                Instant time = event.getStartTime();
                for (Window window : windows) {
                    if (!time.isBefore(window.start()) && time.isBefore(window.end())) print(event, time, window);
                }
            }
        }
    }

    private static void print(RecordedEvent event, Instant time, Window window) {
        var thread = event.getThread("sampledThread");
        // The launch wrapper can rename main after JFR has recorded its thread metadata.
        if (thread == null || !List.of("main", "Client thread", "Render thread").contains(thread.getJavaName())) return;
        RecordedStackTrace trace = event.getStackTrace();
        if (trace == null || trace.getFrames().isEmpty()) return;
        String methods = trace.getFrames().stream()
                .map(frame -> frame.getMethod().getType().getName() + ":" + frame.getMethod().getName())
                .collect(Collectors.joining("\t"));
        System.out.println(window.name() + "\t" + (time.isBefore(window.dispatchEnd()) ? "dispatch" : "after") + "\t" + methods);
    }
}
