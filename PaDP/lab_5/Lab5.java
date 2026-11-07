import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;
import java.util.concurrent.*;

public class Lab5 {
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

        ExecutorService executor = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());
        List<Future<Map<String, List<String>>>> futures = new ArrayList<>();

        for (Path path : javaFiles) {
            Future<Map<String, List<String>>> future = executor.submit(() -> {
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
                return localIndex;
            });
            
            futures.add(future);
        }

        executor.shutdown();

        Map<String, List<String>> globalIndex = new HashMap<>();
        for (Future<Map<String, List<String>>> future : futures) {
            Map<String, List<String>> localIndex = future.get(); 
            
            for (Map.Entry<String, List<String>> entry : localIndex.entrySet()) {
                globalIndex.computeIfAbsent(entry.getKey(), k -> new ArrayList<>())
                           .addAll(entry.getValue());
            }
        }

        globalIndex.forEach((parent, children) -> 
            System.out.println(parent + " -> " + children)
        );

        System.out.println("Всего найдено родительских классов: " + globalIndex.size());
        System.out.println("Всего найдено листьев: " + globalIndex.values().stream().mapToInt(List::size).sum());
    }
}
