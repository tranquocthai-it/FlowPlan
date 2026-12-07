package com.flowplan.repository;

import com.flowplan.model.UserAccount;
import com.flowplan.util.JsonMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public class JsonUserRepository implements UserRepository {

    private static class UsersSnapshot {
        public List<UserAccount> users = new ArrayList<>();
    }

    private final Path storageFile;
    private final List<UserAccount> users = new ArrayList<>();

    public JsonUserRepository(Path storageFile) {
        this.storageFile = storageFile;
        load();
    }

    public static JsonUserRepository inMemory() {
        return new JsonUserRepository(null);
    }

    @Override
    public synchronized Optional<UserAccount> findById(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        for (UserAccount u : users) {
            if (id.equals(u.getId())) {
                return Optional.of(u.copy());
            }
        }
        return Optional.empty();
    }

    @Override
    public synchronized Optional<UserAccount> findByEmail(String normalizedEmail) {
        if (normalizedEmail == null || normalizedEmail.isBlank()) {
            return Optional.empty();
        }
        String needle = normalizedEmail.trim().toLowerCase(Locale.ROOT);
        for (UserAccount u : users) {
            if (u.getEmail() != null && u.getEmail().toLowerCase(Locale.ROOT).equals(needle)) {
                return Optional.of(u.copy());
            }
        }
        return Optional.empty();
    }

    @Override
    public synchronized UserAccount save(UserAccount user) {
        UserAccount toSave = user.copy();
        for (int i = 0; i < users.size(); i++) {
            if (users.get(i).getId().equals(toSave.getId())) {
                users.set(i, toSave);
                persist();
                return toSave.copy();
            }
        }
        users.add(toSave);
        persist();
        return toSave.copy();
    }

    private synchronized void load() {
        if (storageFile == null || !Files.exists(storageFile)) {
            return;
        }
        try {
            UsersSnapshot snap = JsonMapper.get().readValue(storageFile.toFile(), UsersSnapshot.class);
            if (snap != null && snap.users != null) {
                users.clear();
                users.addAll(snap.users);
            }
        } catch (IOException ignored) {
        }
    }

    private void persist() {
        if (storageFile == null) {
            return;
        }
        try {
            Path parent = storageFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            UsersSnapshot snap = new UsersSnapshot();
            snap.users = new ArrayList<>(users);
            JsonMapper.get().writeValue(storageFile.toFile(), snap);
        } catch (IOException ex) {
            throw new IllegalStateException("Không thể lưu danh sách tài khoản xuống file: " + storageFile, ex);
        }
    }
}
