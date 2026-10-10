import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;

public class Lab3 {
    public static void main(String[] args) throws Exception {
        Map<String, List<String>> index = new HashMap<>();

        String type = "(?:class|interface)";
        String name = "(\\w+)";
        String generics = "(?:<[^>]+>)?";
        String extendsPart = "(?:\\s+extends\\s+([\\w]+(?:\\s*,\\s*[\\w]+)*))?";
        String implementsPart = "(?:\\s+implements\\s+([\\w]+(?:\\s*,\\s*[\\w]+)*))?";
        
        Pattern pattern = Pattern.compile(type + "\\s+" + name + generics + extendsPart + implementsPart);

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
                    } catch (Exception e) {
                        throw new RuntimeException("Exception: " + e + " in file: " + path);
                    }
                });
        }

        index.forEach((parent, children) -> 
            System.out.println(parent + " -> " + children)
        );
    }
}
