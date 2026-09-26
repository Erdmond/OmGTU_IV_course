import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;

public class Lab2 {
    public static void main(String[] args) throws Exception {
        Map<String, List<String>> index = new HashMap<>();
        Pattern pattern = Pattern.compile(
            "(?:class|interface)\\s+(\\w+)(?:<[^>]+>)?(?:\\s+extends\\s+([\\w]+(?:\\s*,\\s*[\\w]+)*))?(?:\\s+implements\\s+([\\w]+(?:\\s*,\\s*[\\w]+)*))?"
        );

        try (Stream<Path> paths = Files.walk(Path.of("."))) {
            paths.filter(p -> p.toString().endsWith(".java"))
                 .forEach(path -> {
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
                                     List<String> children = index.getOrDefault(parent, new ArrayList<>());
                                     children.add(child);
                                     index.put(parent, children);
                                 });
                         }
                     } catch (Exception e) { throw new RuntimeException(e); }
                 });
        }

        index.forEach((parent, children) -> System.out.println(parent + " -> " + children));
    }
}
