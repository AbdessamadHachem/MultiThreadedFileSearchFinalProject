package Main;

import java.io.*;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.List;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Scanner;

public class MultiThreadedFileSearch {

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);


        System.out.print("Enter folder path: ");
        String folderPath = scanner.nextLine();
        if (!Files.exists(Paths.get(folderPath))){
            System.err.println("❌ Error: Folder path does not exist.");
            return;
        }
        if (!Files.isDirectory(Paths.get(folderPath))) {
            System.err.println("❌ Error: The provided path is not a directory.");
            return;
        }


        System.out.print("Enter word to search: ");
        String searchString = scanner.nextLine();


        System.out.print("Enter file extensions to search (comma-separated, e.g., txt,log): ");
        String extensionsInput = scanner.nextLine();
        List<String> extensions = List.of(extensionsInput.split(","));


        int threadPoolSize = 4;
        System.out.print("Enter number of threads (Default = 4): ");
        String threadInput = scanner.nextLine();
        if (!threadInput.isEmpty()) {
            try {
                threadPoolSize = Integer.parseInt(threadInput);
                if (threadPoolSize <= 0) {
                    System.out.println("⚠️ Invalid input. Using default thread pool size: 4");
                    threadPoolSize = 4;
                }
            } catch (NumberFormatException e) {
                System.out.println("⚠️ Invalid input. Using default thread pool size: 4");
            }
        }


        System.out.print("Enter output file name (Default = output.txt): ");
        String outputFile = scanner.nextLine();
        if (outputFile.isEmpty()) {
            outputFile = "output.txt";
        }


        System.out.print("Append to output file? (yes/no, Default = no): ");
        String appendInput = scanner.nextLine();
        boolean appendToFile = appendInput.equalsIgnoreCase("yes");


        System.out.print("Case-sensitive search? (yes/no, Default = no): ");
        String caseSensitiveInput = scanner.nextLine();
        boolean caseSensitive = caseSensitiveInput.equalsIgnoreCase("yes");

        scanner.close();


        ExecutorService executor = Executors.newFixedThreadPool(threadPoolSize);
        List<String> results = Collections.synchronizedList(new ArrayList<>());

        try {

            Files.walk(Paths.get(folderPath))
                    .filter(Files::isRegularFile)
                    .filter(path -> extensions.stream().anyMatch(ext -> path.toString().endsWith("." + ext)))
                    .forEach(path -> executor.execute(new FileSearchTask(path.toFile(), searchString, results, caseSensitive)));
        } catch (IOException e) {
            System.err.println("❌ Error walking through files: " + e.getMessage());
            executor.shutdown();
            return;
        }


        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.MINUTES)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }


        writeResultsToFile(results, outputFile, appendToFile);
        System.out.println("✅ Search completed. Results saved in: " + outputFile);
    }

    static class FileSearchTask implements Runnable {
        private final File file;
        private final String searchString;
        private final List<String> results;
        private final boolean caseSensitive;

        public FileSearchTask(File file, String searchString, List<String> results, boolean caseSensitive) {
            this.file = file;
            this.searchString = searchString;
            this.results = results;
            this.caseSensitive = caseSensitive;
        }

        @Override
        public void run() {
            try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                String line;
                int lineCount = 0;
                while ((line = reader.readLine()) != null) {
                    lineCount++;
                    boolean found;
                    if (caseSensitive) {
                        found = line.contains(searchString);
                    } else {
                        found = line.toLowerCase().contains(searchString.toLowerCase());
                    }
                    if (found) {
                        String result = "Found in: " + file.getName() + " | Line " + lineCount + ": " + line;
                        results.add(result);
                    }
                }
            } catch (IOException e) {
                System.err.println("❌ Error reading file: " + file.getName());
            }
        }
    }

    private static void writeResultsToFile(List<String> results, String outputFile, boolean append) {
        try (BufferedWriter writer = Files.newBufferedWriter(Paths.get(outputFile),
                append ? StandardOpenOption.CREATE : StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE)) {
            for (String result : results) {
                writer.write(result);
                writer.newLine();
            }
        } catch (IOException e) {
            System.err.println("❌ Error writing results to file: " + outputFile);
        }
    }
}