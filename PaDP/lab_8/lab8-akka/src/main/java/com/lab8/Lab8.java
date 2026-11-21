package com.lab8;

import akka.actor.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class Lab8 {

    static class ProcessFile {
        final Path filePath;
        ProcessFile(Path filePath) { this.filePath = filePath; }
    }

    static class PartialResult {
        final Map<String, List<String>> localIndex;
        PartialResult(Map<String, List<String>> localIndex) { this.localIndex = localIndex; }
    }

    static class WorkerDone {}

    static class FinishAndSendResult {}

    static class FinalResult {
        final Map<String, List<String>> globalIndex;
        FinalResult(Map<String, List<String>> globalIndex) { this.globalIndex = globalIndex; }
    }

    public static class Worker extends AbstractActor {
        private static final Pattern PATTERN = Pattern.compile(
                "(?:class|interface)\\s+(\\w+)(?:<[^>]+>)?(?:\\s+extends\\s+([\\w]+(?:\\s*,\\s*[\\w]+)*))?(?:\\s+implements\\s+([\\w]+(?:\\s*,\\s*[\\w]+)*))?"
        );

        private final ActorRef reducer;
        private final ActorRef master;

        public Worker(ActorRef reducer, ActorRef master) {
            this.reducer = reducer;
            this.master = master;
        }

        @Override
        public Receive createReceive() {
            return receiveBuilder()
                .match(ProcessFile.class, msg -> {
                    Map<String, List<String>> localIndex = new HashMap<>();
                    
                    try {
                        String text = new String(Files.readAllBytes(msg.filePath), StandardCharsets.UTF_8)
                                .replaceAll("/\\*[\\s\\S]*?\\*/", " ")
                                .replaceAll("//.*", "")
                                .replaceAll("\"[^\"]*\"", "\"\"");

                        Matcher m = PATTERN.matcher(text);
                        while (m.find()) {
                            String child = m.group(1);
                            String ext = m.group(2);
                            String impl = m.group(3);

                            if (ext != null) {
                                for (String parent : ext.split(",")) {
                                    localIndex.computeIfAbsent(parent.trim(), k -> new ArrayList<>()).add(child);
                                }
                            }
                            if (impl != null) {
                                for (String parent : impl.split(",")) {
                                    localIndex.computeIfAbsent(parent.trim(), k -> new ArrayList<>()).add(child);
                                }
                            }
                        }
                    } catch (IOException e) {
                        System.err.println("Ошибка чтения файла: " + msg.filePath);
                    }

                    reducer.tell(new PartialResult(localIndex), getSelf());
                    master.tell(new WorkerDone(), getSelf());
                })
                .build();
        }
    }

    public static class Reducer extends AbstractActor {
        private final Map<String, List<String>> globalIndex = new HashMap<>();

        @Override
        public Receive createReceive() {
            return receiveBuilder()
                .match(PartialResult.class, msg -> {
                    for (Map.Entry<String, List<String>> entry : msg.localIndex.entrySet()) {
                        globalIndex.computeIfAbsent(entry.getKey(), k -> new ArrayList<>())
                                   .addAll(entry.getValue());
                    }
                })
                .match(FinishAndSendResult.class, msg -> {
                    getSender().tell(new FinalResult(globalIndex), getSelf());
                })
                .build();
        }
    }

    public static class Master extends AbstractActor {
        private final List<Path> files;
        private final ActorRef reducer;
        private final int workersCount;
        private int completedWorkers = 0;

        public Master(List<Path> files, ActorRef reducer, int workersCount) {
            this.files = files;
            this.reducer = reducer;
            this.workersCount = workersCount;
        }

        @Override
        public Receive createReceive() {
            return receiveBuilder()
                .matchEquals("start", msg -> {
                    List<ActorRef> workers = new ArrayList<>();
                    for (int i = 0; i < workersCount; i++) {
                        ActorRef worker = getContext().actorOf(
                            Props.create(Worker.class, () -> new Worker(reducer, getSelf())),
                            "worker-" + i
                        );
                        workers.add(worker);
                    }

                    for (int i = 0; i < files.size(); i++) {
                        workers.get(i % workersCount).tell(new ProcessFile(files.get(i)), getSelf());
                    }
                })
                .match(WorkerDone.class, msg -> {
                    completedWorkers++;
                    if (completedWorkers == files.size()) {
                        reducer.tell(new FinishAndSendResult(), getSelf());
                    }
                })
                .match(FinalResult.class, msg -> {
                    msg.globalIndex.forEach((parent, children) -> 
                        System.out.println(parent + " -> " + children)
                    );
                    System.out.println("\nВсего родительских классов: " + msg.globalIndex.size());
                    System.out.println("Всего наследников: " + 
                        msg.globalIndex.values().stream().mapToInt(List::size).sum());
                    
                    getContext().getSystem().terminate();
                })
                .build();
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.err.println("Использование: Lab8 <input_directory> [workers_count]");
            System.exit(1);
        }

        Path inputDir = Paths.get(args[0]);
        int workersCount = args.length > 1 ? Integer.parseInt(args[1]) : Runtime.getRuntime().availableProcessors();

        List<Path> javaFiles;
        try (Stream<Path> paths = Files.walk(inputDir)) {
            javaFiles = paths
                .filter(p -> p.toString().endsWith(".java"))
                .collect(Collectors.toList());
        }

        ActorSystem system = ActorSystem.create("Lab8System");

        ActorRef reducer = system.actorOf(Props.create(Reducer.class, Reducer::new), "reducer");
        ActorRef master = system.actorOf(Props.create(Master.class, () -> new Master(javaFiles, reducer, workersCount)), "master");

        master.tell("start", ActorRef.noSender());
    }
}
