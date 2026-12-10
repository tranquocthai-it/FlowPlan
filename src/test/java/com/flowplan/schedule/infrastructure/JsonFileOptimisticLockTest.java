package com.flowplan.schedule.infrastructure;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.expectThrows;

import com.flowplan.schedule.domain.CalendarItem;
import com.flowplan.shared.error.ConflictException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/** ARCH-09: chế độ file JSON có cùng quy tắc khóa lạc quan theo {@code version} như PostgreSQL. */
public class JsonFileOptimisticLockTest {

    private Path dir;
    private JsonFileScheduleRepository repo;

    @BeforeMethod
    public void createRepo() throws IOException {
        dir = Files.createTempDirectory("flowplan-arch09");
        repo = new JsonFileScheduleRepository(dir.resolve("schedule.json"));
    }

    @AfterMethod(alwaysRun = true)
    public void deleteDir() throws IOException {
        try (Stream<Path> files = Files.walk(dir)) {
            files.sorted((a, b) -> b.compareTo(a)).forEach(p -> p.toFile().delete());
        }
    }

    @Test(description = "ARCH-09: sự kiện mới có version 0, mỗi lần lưu tăng 1; lưu bằng version cũ bị từ chối")
    public void staleVersionIsRejected() {
        CalendarItem created = repo.saveItem(item());
        assertEquals(created.getVersion(), Integer.valueOf(0));

        CalendarItem first = repo.findItemById("evt-lock").orElseThrow();
        CalendarItem second = repo.findItemById("evt-lock").orElseThrow();
        assertEquals(repo.saveItem(first).getVersion(), Integer.valueOf(1));

        expectThrows(ConflictException.class, () -> repo.saveItem(second));
        assertEquals(repo.findItemById("evt-lock").orElseThrow().getVersion(), Integer.valueOf(1));
    }

    @Test(description = "ARCH-09: lưu không kèm version (client cũ) vẫn được và vẫn tăng version")
    public void missingVersionIsLastWriteWins() {
        repo.saveItem(item());
        CalendarItem blind = item();
        blind.setTitle("Ghi đè");

        assertEquals(repo.saveItem(blind).getVersion(), Integer.valueOf(1));
        assertEquals(repo.findItemById("evt-lock").orElseThrow().getTitle(), "Ghi đè");
    }

    private static CalendarItem item() {
        CalendarItem item = new CalendarItem();
        item.setId("evt-lock");
        item.setTitle("Khóa lạc quan");
        item.setStartDate("2026-12-10");
        item.setEndDate("2026-12-10");
        return item;
    }
}
