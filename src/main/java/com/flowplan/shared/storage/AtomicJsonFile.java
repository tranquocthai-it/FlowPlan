package com.flowplan.shared.storage;

import com.flowplan.shared.json.JsonMapper;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Optional;

/**
 * Đọc / ghi file JSON an toàn (SEC-02).
 *
 * <ul>
 *   <li>Ghi: ghi ra file tạm cùng thư mục, ép xuống đĩa, giữ bản cũ thành {@code .bak}, rồi đổi tên nguyên tử đè lên
 *       file chính. Server tắt giữa chừng thì file chính vẫn là bản cũ nguyên vẹn.
 *   <li>Đọc: file chính hỏng thì đổi tên thành {@code .corrupt-<thời điểm>} (không xóa, không ghi đè) rồi thử bản
 *       {@code .bak}.
 * </ul>
 */
public final class AtomicJsonFile {

    private AtomicJsonFile() {}

    public static Path backupOf(Path file) {
        return file.resolveSibling(file.getFileName() + ".bak");
    }

    public static void write(Path file, Object value) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        Files.createDirectories(parent);
        Path tmp = Files.createTempFile(parent, file.getFileName().toString(), ".tmp");
        try {
            byte[] json = JsonMapper.get().writeValueAsBytes(value);
            try (FileChannel channel = FileChannel.open(tmp, StandardOpenOption.WRITE)) {
                ByteBuffer buffer = ByteBuffer.wrap(json);
                while (buffer.hasRemaining()) {
                    channel.write(buffer);
                }
                channel.force(true);
            }
            if (Files.exists(file)) {
                Files.copy(file, backupOf(file), StandardCopyOption.REPLACE_EXISTING);
            }
            try {
                Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    public static <T> Optional<T> read(Path file, Class<T> type) {
        if (Files.exists(file)) {
            try {
                return Optional.ofNullable(JsonMapper.get().readValue(file.toFile(), type));
            } catch (IOException ex) {
                quarantine(file);
            }
        }
        Path backup = backupOf(file);
        if (Files.exists(backup)) {
            try {
                return Optional.ofNullable(JsonMapper.get().readValue(backup.toFile(), type));
            } catch (IOException ignored) {
                // Bản sao lưu cũng hỏng: coi như chưa có dữ liệu, file hỏng đã được giữ lại.
            }
        }
        return Optional.empty();
    }

    private static void quarantine(Path file) {
        Path target = file.resolveSibling(file.getFileName() + ".corrupt-" + System.currentTimeMillis());
        try {
            Files.move(file, target);
        } catch (IOException ex) {
            throw new IllegalStateException("File dữ liệu bị hỏng và không thể giữ lại để khôi phục: " + file, ex);
        }
    }
}
