package com.flowplan.shared.storage;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.expectThrows;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Stream;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/** Unit test cho ghi file JSON nguyên tử (SEC-02). */
public class AtomicJsonFileTest {

    /** Đối tượng mà Jackson không tuần tự hóa được: mô phỏng lỗi giữa lúc ghi. */
    public static class Unserializable {
        public String getBoom() {
            throw new IllegalStateException("boom");
        }
    }

    private Path dir;
    private Path file;

    @BeforeMethod
    public void createDir() throws IOException {
        dir = Files.createTempDirectory("flowplan-atomic");
        file = dir.resolve("data.json");
    }

    @AfterMethod(alwaysRun = true)
    public void deleteDir() throws IOException {
        try (Stream<Path> files = Files.walk(dir)) {
            files.sorted((a, b) -> b.compareTo(a)).forEach(p -> p.toFile().delete());
        }
    }

    @Test(description = "Ghi rồi đọc lại đúng nội dung, không để lại file tạm")
    public void writeThenReadRoundTrip() throws IOException {
        AtomicJsonFile.write(file, Map.of("v", 1));

        assertEquals(AtomicJsonFile.read(file, Map.class).orElseThrow().get("v"), 1);
        assertEquals(countFiles(".tmp"), 0);
    }

    @Test(description = "Lần ghi sau giữ bản trước thành .bak")
    public void keepsPreviousVersionAsBackup() throws IOException {
        AtomicJsonFile.write(file, Map.of("v", 1));
        AtomicJsonFile.write(file, Map.of("v", 2));

        String backup = Files.readString(AtomicJsonFile.backupOf(file), StandardCharsets.UTF_8);
        assertTrue(backup.contains("1"), backup);
        assertEquals(AtomicJsonFile.read(file, Map.class).orElseThrow().get("v"), 2);
    }

    @Test(description = "Ghi lỗi giữa chừng thì file cũ còn nguyên")
    public void failedWriteKeepsExistingFile() throws IOException {
        AtomicJsonFile.write(file, Map.of("v", 1));

        expectThrows(IOException.class, () -> AtomicJsonFile.write(file, new Unserializable()));

        assertEquals(AtomicJsonFile.read(file, Map.class).orElseThrow().get("v"), 1);
        assertEquals(countFiles(".tmp"), 0);
    }

    @Test(description = "Không có file thì trả về rỗng")
    public void missingFileIsEmpty() {
        assertFalse(AtomicJsonFile.read(file, Map.class).isPresent());
    }

    private long countFiles(String suffix) throws IOException {
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(p -> p.toString().endsWith(suffix)).count();
        }
    }
}
