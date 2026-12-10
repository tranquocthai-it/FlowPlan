package com.flowplan.schedule.infrastructure;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import com.flowplan.auth.domain.UserAccount;
import com.flowplan.auth.infrastructure.JsonUserRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/** Test hồi quy SEC-02: file JSON hỏng không được làm mất dữ liệu cũ một cách âm thầm. */
public class JsonFileStorageRegressionTest {

    private static final String CORRUPT = "{\"users\": [ {\"id\": \"u-1\", \"email\": \"an@";

    private Path dir;

    @BeforeMethod
    public void createDir() throws IOException {
        dir = Files.createTempDirectory("flowplan-sec02");
    }

    @AfterMethod(alwaysRun = true)
    public void deleteDir() throws IOException {
        try (Stream<Path> files = Files.walk(dir)) {
            files.sorted((a, b) -> b.compareTo(a)).forEach(p -> p.toFile().delete());
        }
    }

    @Test(description = "SEC-02: file người dùng hỏng được giữ lại, không bị ghi đè khi lưu lần sau")
    public void corruptUserFileIsKeptAside() throws IOException {
        Path file = dir.resolve("users.json");
        Files.writeString(file, CORRUPT, StandardCharsets.UTF_8);

        JsonUserRepository repo = new JsonUserRepository(file);
        repo.save(user("u-2", "binh@example.com"));

        List<Path> kept = filesStartingWith("users.json.corrupt-");
        assertEquals(kept.size(), 1, "phải giữ lại đúng một bản file hỏng");
        assertEquals(Files.readString(kept.get(0), StandardCharsets.UTF_8), CORRUPT);
    }

    @Test(description = "SEC-02: file lịch hỏng được giữ lại trước khi nạp dữ liệu mẫu")
    public void corruptScheduleFileIsKeptAside() throws IOException {
        Path file = dir.resolve("schedule.json");
        Files.writeString(file, "{\"calendars\": [", StandardCharsets.UTF_8);

        new JsonFileScheduleRepository(file);

        assertEquals(filesStartingWith("schedule.json.corrupt-").size(), 1);
    }

    @Test(description = "SEC-02: file chính hỏng thì nạp lại từ bản .bak")
    public void restoresUsersFromBackup() throws IOException {
        Path file = dir.resolve("users.json");
        JsonUserRepository first = new JsonUserRepository(file);
        first.save(user("u-1", "an@example.com"));
        first.save(user("u-2", "binh@example.com")); // .bak giữ trạng thái chỉ có u-1

        Files.writeString(file, CORRUPT, StandardCharsets.UTF_8);
        JsonUserRepository reopened = new JsonUserRepository(file);

        assertTrue(reopened.findByEmail("an@example.com").isPresent());
    }

    private List<Path> filesStartingWith(String prefix) throws IOException {
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(p -> p.getFileName().toString().startsWith(prefix))
                    .toList();
        }
    }

    private static UserAccount user(String id, String email) {
        UserAccount u = new UserAccount();
        u.setId(id);
        u.setEmail(email);
        return u;
    }
}
