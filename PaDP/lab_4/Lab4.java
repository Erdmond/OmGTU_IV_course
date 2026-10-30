import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.locks.ReentrantLock;

public class Lab4 {
    public static void main(String[] args) throws Exception {
        Map<String, List<String>> index = new HashMap<>();
        final ReentrantLock lock = new ReentrantLock();

        String type = "(?:class|interface)";
        String name = "(\\w+)";
        String generics = "(?:<[^>]+>)?";
        String extendsPart = "(?:\\s+extends\\s+([\\w]+(?:\\s*,\\s*[\\w]+)*))?";
        String implementsPart = "(?:\\s+implements\\s+([\\w]+(?:\\s*,\\s*[\\w]+)*))?";
        
        Pattern pattern = Pattern.compile(type + "\\s+" + name + generics + extendsPart + implementsPart);

        List<Path> javaFiles = Files.walk(Path.of("../lab_3"))
                .filter(p -> p.toString().endsWith(".java"))
                .toList();

        CountDownLatch latch = new CountDownLatch(javaFiles.size());

        for (Path path : javaFiles) {
            Thread worker = new Thread(() -> {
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
                                    lock.lock();
                                    try {
                                        List<String> children = index.getOrDefault(parent, new ArrayList<>());
                                        children.add(child);
                                        index.put(parent, children);
                                    } finally {
                                        lock.unlock();
                                    }
                                });
                    }
                } catch (Exception e) {
                    System.err.println("Ошибка в файле: " + path);
                } finally {
                    latch.countDown();
                }
            });
            worker.start();
        }

        latch.await();

        index.forEach((parent, children) -> 
            System.out.println(parent + " -> " + children)
        );

        System.out.println("Всего найдено родительских классов: " + index.size());
        System.out.println("Всего найдено листьев: " + index.values().stream().mapToInt(List::size).sum());
    }
}
