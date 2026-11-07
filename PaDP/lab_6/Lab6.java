import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;
import java.util.concurrent.*;

public class Lab6 {
    private static final Path POISON_PILL = Path.of("__POISON_PILL__");

    public static void main(String[] args) throws Exception {
        String type = "(?:class|interface)";
        String name = "(\\w+)";
        String generics = "(?:<[^>]+>)?";
        String extendsPart = "(?:\\s+extends\\s+([\\w]+(?:\\s*,\\s*[\\w]+)*))?";
        String implementsPart = "(?:\\s+implements\\s+([\\w]+(?:\\s*,\\s*[\\w]+)*))?";
        
        Pattern pattern = Pattern.compile(type + "\\s+" + name + generics + extendsPart + implementsPart);

        List<Path> javaFiles = Files.walk(Path.of("../lab_3"))
                .filter(p -> p.toString().endsWith(".java"))
                .toList();

        int workersCount = Runtime.getRuntime().availableProcessors();
        BlockingQueue<Path> tasks = new LinkedBlockingQueue<>(50);
        BlockingQueue<Optional<Map<String, List<String>>>> results = new LinkedBlockingQueue<>(50);

        List<Thread> workers = new ArrayList<>();
        for (int i = 0; i < workersCount; i++) {
            Thread worker = new Thread(() -> {
                while (true) {
                    try {
                        Path path = tasks.take();
                        
                        if (path.equals(POISON_PILL)) {
                            results.put(Optional.empty());
                            break;
                        }

                        Map<String, List<String>> localIndex = new HashMap<>();
                        try {
                            String text = Files.readString(path)
                                    .replaceAll("/\\*[\\s\\S]*?\\*/", " ")
                                    .replaceAll("//.*", "")
                                    .replaceAll("\"[^\"]*\"", "\"\"");

                            Matcher m = pattern.matcher(text);
                            while (m.find()) {
                                String child = m.group(1);

                                Stream.of(m.group(2), m.group(3))
                                        .filter(Objects::nonNull)
                                        .flatMap(s -> Arrays.stream(s.split(",")))
                                        .map(String::trim)
                                        .forEach(parent -> {
                                            List<String> children = localIndex.getOrDefault(parent, new ArrayList<>());
                                            children.add(child);
                                            localIndex.put(parent, children);
                                        });
                            }
                        } catch (Exception e) {
                            System.err.println("Ошибка в файле: " + path);
                        }
                        results.put(Optional.of(localIndex));
                        
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            });
            worker.start();
            workers.add(worker);
        }

        Thread producer = new Thread(() -> {
            try {
                for (Path path : javaFiles) {
                    tasks.put(path);
                }

                for (int i = 0; i < workersCount; i++) {
                    tasks.put(POISON_PILL);
                }
            } catch (InterruptedException e) {
                System.out.println("Ошибка в потоке: " + e);
                Thread.currentThread().interrupt();
            }
        });
        producer.start();

        Map<String, List<String>> globalIndex = new HashMap<>();
        int finishedWorkers = 0;

        while (finishedWorkers < workersCount) {
            Optional<Map<String, List<String>>> result = results.take();
            
            if (result.isEmpty()) {
                finishedWorkers++;
            } else {
                for (Map.Entry<String, List<String>> entry : result.get().entrySet()) {
                    globalIndex.computeIfAbsent(entry.getKey(), k -> new ArrayList<>())
                               .addAll(entry.getValue());
                }
            }
        }

        producer.join();
        
        for (Thread worker : workers) {
            worker.join();
        }

        globalIndex.forEach((parent, children) -> 
            System.out.println(parent + " -> " + children)
        );

        System.out.println("Всего найдено родительских классов: " + globalIndex.size());
        System.out.println("Всего найдено листьев: " + globalIndex.values().stream().mapToInt(List::size).sum());
    }
}
