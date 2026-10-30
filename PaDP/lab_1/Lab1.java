import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import static java.util.stream.Collectors.*;

public class Lab1 {
    public static void main(String[] args) throws Exception {
        Pattern.compile("\\p{L}+")
            .matcher(String.join(" ", Files.readAllLines(Path.of("ПиРП\\lab_1\\test1.txt"))))
            .results()
            .map(m -> m.group().toLowerCase())
            .collect(groupingBy(w -> w, counting()))
            .forEach((w, c) -> System.out.println(w + ": " + c));
    }
}
