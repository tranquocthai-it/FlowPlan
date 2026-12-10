package com.flowplan.schedule.infrastructure;

import com.flowplan.schedule.domain.CalendarItem;
import com.flowplan.schedule.domain.ScheduleRepository;
import com.flowplan.schedule.domain.UserCalendar;
import com.flowplan.shared.error.ConflictException;
import com.flowplan.shared.storage.AtomicJsonFile;
import com.flowplan.shared.time.UserTime;
import java.io.IOException;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Triển khai lưu trữ bền vững bằng tệp JSON phía Backend (thread-safe).
 * Nếu không cấu hình đường dẫn file (null), chạy thuần bộ nhớ (in-memory) phù hợp cho Unit Test.
 */
public class JsonFileScheduleRepository implements ScheduleRepository {

    public static final String DEFAULT_TODAY = "2026-12-01";

    private static class StoreSnapshot {
        public List<UserCalendar> calendars = new ArrayList<>();
        public List<CalendarItem> items = new ArrayList<>();
    }

    private final Path storageFile;
    private final boolean seedMinimalForNewUser;
    private final UserTime userTime;
    private final List<UserCalendar> calendars = new ArrayList<>();
    private final List<CalendarItem> items = new ArrayList<>();

    public JsonFileScheduleRepository(Path storageFile) {
        this(storageFile, false, UserTime.systemDefault());
    }

    public JsonFileScheduleRepository(Path storageFile, boolean seedMinimalForNewUser, UserTime userTime) {
        this.storageFile = storageFile;
        this.seedMinimalForNewUser = seedMinimalForNewUser;
        this.userTime = userTime;
        loadOrSeed();
    }

    public static JsonFileScheduleRepository inMemory(UserTime userTime) {
        return new JsonFileScheduleRepository(null, false, userTime);
    }

    @Override
    public synchronized List<CalendarItem> findAllItems() {
        List<CalendarItem> copy = new ArrayList<>(items.size());
        for (CalendarItem it : items) {
            copy.add(versioned(it));
        }
        return copy;
    }

    @Override
    public synchronized Optional<CalendarItem> findItemById(String id) {
        for (CalendarItem it : items) {
            if (it.getId().equals(id)) {
                return Optional.of(versioned(it));
            }
        }
        return Optional.empty();
    }

    @Override
    public synchronized CalendarItem saveItem(CalendarItem item) {
        return saveItems(List.of(item)).get(0);
    }

    /**
     * Khóa lạc quan như kho PostgreSQL (ARCH-09): kiểm tra {@code version} của mọi bản trước rồi mới ghi, nên một bản
     * lệch thì không bản nào được lưu.
     */
    @Override
    public synchronized List<CalendarItem> saveItems(List<CalendarItem> toSave) {
        List<CalendarItem> prepared = new ArrayList<>(toSave.size());
        for (CalendarItem item : toSave) {
            CalendarItem copy = item.copy();
            int index = indexOf(copy.getId());
            if (index < 0) {
                copy.setVersion(0);
            } else {
                int current = versionOf(items.get(index));
                if (copy.getVersion() != null && copy.getVersion() != current) {
                    throw new ConflictException("Sự kiện \"" + copy.getTitle() + "\" vừa được sửa ở nơi khác (bản "
                            + current + ", bạn đang sửa bản " + copy.getVersion() + "). Hãy tải lại rồi sửa tiếp.");
                }
                copy.setVersion(current + 1);
            }
            prepared.add(copy);
        }
        List<CalendarItem> saved = new ArrayList<>(prepared.size());
        for (CalendarItem copy : prepared) {
            int index = indexOf(copy.getId());
            if (index >= 0) {
                items.set(index, copy);
            } else {
                items.add(0, copy);
            }
            saved.add(copy.copy());
        }
        persist();
        return saved;
    }

    private int indexOf(String id) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    /** Dữ liệu lưu trước ARCH-09 chưa có version: coi là bản 0. */
    private static int versionOf(CalendarItem item) {
        return item.getVersion() == null ? 0 : item.getVersion();
    }

    private static CalendarItem versioned(CalendarItem item) {
        CalendarItem copy = item.copy();
        copy.setVersion(versionOf(item));
        return copy;
    }

    @Override
    public synchronized boolean deleteItem(String id) {
        boolean removed = items.removeIf(i -> i.getId().equals(id));
        if (removed) {
            persist();
        }
        return removed;
    }

    @Override
    public synchronized List<UserCalendar> findAllCalendars() {
        List<UserCalendar> copy = new ArrayList<>(calendars.size());
        for (UserCalendar c : calendars) {
            copy.add(c.copy());
        }
        return copy;
    }

    @Override
    public synchronized Optional<UserCalendar> findCalendarById(String id) {
        for (UserCalendar c : calendars) {
            if (c.getId().equals(id)) {
                return Optional.of(c.copy());
            }
        }
        return Optional.empty();
    }

    @Override
    public synchronized UserCalendar saveCalendar(UserCalendar calendar) {
        UserCalendar toSave = calendar.copy();
        for (int i = 0; i < calendars.size(); i++) {
            if (calendars.get(i).getId().equals(toSave.getId())) {
                calendars.set(i, toSave);
                persist();
                return toSave.copy();
            }
        }
        calendars.add(toSave);
        persist();
        return toSave.copy();
    }

    @Override
    public synchronized boolean deleteCalendar(String id) {
        boolean removed = calendars.removeIf(c -> c.getId().equals(id));
        if (removed) {
            persist();
        }
        return removed;
    }

    @Override
    public synchronized void deleteItemsByCalendarId(String calendarId) {
        boolean removed = items.removeIf(i -> calendarId.equals(i.getCalendarId()));
        if (removed) {
            persist();
        }
    }

    @Override
    public synchronized void resetToDefaultData() {
        resetToDefaultData(DEFAULT_TODAY);
    }

    @Override
    public synchronized void resetToDefaultData(String baseDate) {
        String anchor = (baseDate == null || baseDate.isBlank()) ? DEFAULT_TODAY : baseDate;
        calendars.clear();
        calendars.addAll(createDefaultCalendars());
        items.clear();
        items.addAll(createDefaultItems(anchor));
        persist();
    }

    @Override
    public synchronized void seedFreshUserWorkspace(String baseDate) {
        String anchor =
                (baseDate == null || baseDate.isBlank()) ? userTime.today().toString() : baseDate;
        calendars.clear();
        calendars.addAll(createDefaultCalendars());
        items.clear();
        items.addAll(createWelcomeItems(anchor));
        persist();
    }

    private synchronized void loadOrSeed() {
        if (storageFile != null) {
            // File hỏng được AtomicJsonFile giữ lại (.corrupt-*) và thử bản .bak trước khi nạp dữ liệu mẫu.
            StoreSnapshot snap =
                    AtomicJsonFile.read(storageFile, StoreSnapshot.class).orElse(null);
            if (snap != null && snap.calendars != null && !snap.calendars.isEmpty()) {
                calendars.clear();
                calendars.addAll(snap.calendars);
                items.clear();
                if (snap.items != null) {
                    items.addAll(snap.items);
                }
                return;
            }
        }
        if (seedMinimalForNewUser) {
            seedFreshUserWorkspace(userTime.today().toString());
        } else {
            resetToDefaultData();
        }
    }

    private void persist() {
        if (storageFile == null) {
            return;
        }
        try {
            StoreSnapshot snap = new StoreSnapshot();
            snap.calendars = new ArrayList<>(calendars);
            snap.items = new ArrayList<>(items);
            AtomicJsonFile.write(storageFile, snap);
        } catch (IOException ex) {
            throw new IllegalStateException("Không thể ghi dữ liệu FlowPlan xuống file: " + storageFile, ex);
        }
    }

    public static List<UserCalendar> createDefaultCalendars() {
        List<UserCalendar> list = new ArrayList<>();
        list.add(new UserCalendar("cal-personal", "Lịch cá nhân", "#0284C7", true, true));
        list.add(new UserCalendar("cal-work", "Công việc", "#0D9488", true, false));
        list.add(new UserCalendar("cal-study", "Học tập & Dự án", "#7C3AED", true, false));
        list.add(new UserCalendar("cal-tasks", "Việc cần làm (Tasks)", "#4F46E5", true, false));
        list.add(new UserCalendar("cal-holidays", "Ngày lễ & Sự kiện", "#E11D48", true, false));
        return list;
    }

    public static List<CalendarItem> createDefaultItems(String todayStr) {
        String mon = startOfWeek(todayStr);
        List<CalendarItem> list = new ArrayList<>();

        CalendarItem evt1 = new CalendarItem();
        evt1.setId("evt-1");
        evt1.setKind("event");
        evt1.setTitle("Sprint Review — Thiết kế sản phẩm");
        evt1.setCalendarId("cal-work");
        evt1.setStartDate(todayStr);
        evt1.setEndDate(todayStr);
        evt1.setStartTime("09:00");
        evt1.setEndTime("10:30");
        evt1.setRecurrence("weekly");
        evt1.setLocation("Phòng họp tầng 4 — Tòa nhà Innovation");
        evt1.setVideoLink("https://meet.google.com/fpl-qwer-xyz");
        evt1.setGuests(List.of("minh.nguyen@company.vn", "lan.tran@company.vn"));
        evt1.setReminders(List.of(10, 30));
        evt1.setAvailability("busy");
        evt1.setVisibility("default");
        evt1.setDescription(
                "Rà soát tiến độ giao diện lịch tuần, thống nhất kế hoạch triển khai Backend và phân công kiểm thử.");
        list.add(evt1);

        CalendarItem evt2 = new CalendarItem();
        evt2.setId("evt-2");
        evt2.setKind("event");
        evt2.setTitle("Chiến dịch chạy bộ & thể lực tháng 12");
        evt2.setCalendarId("cal-personal");
        evt2.setColorOverride("#10B981");
        evt2.setStartDate(todayStr);
        evt2.setEndDate(addDays(todayStr, 3));
        evt2.setStartTime("17:30");
        evt2.setEndTime("18:30");
        evt2.setRecurrence("none");
        evt2.setLocation("Công viên Thống Nhất");
        evt2.setReminders(List.of(30));
        evt2.setAvailability("free");
        evt2.setVisibility("default");
        evt2.setDescription("Duy trì chạy bộ 5km mỗi buổi chiều trong 4 ngày liên tiếp.");
        list.add(evt2);

        CalendarItem evt3 = new CalendarItem();
        evt3.setId("evt-3");
        evt3.setKind("event");
        evt3.setTitle("Học & thực hành thiết kế Database Backend");
        evt3.setCalendarId("cal-study");
        evt3.setStartDate(todayStr);
        evt3.setEndDate(todayStr);
        evt3.setStartTime("14:00");
        evt3.setEndTime("16:00");
        evt3.setRecurrence("weekdays");
        evt3.setLocation("Góc làm việc");
        evt3.setReminders(List.of(15));
        evt3.setAvailability("busy");
        evt3.setVisibility("private");
        evt3.setDescription("Thiết kế ERD, tối ưu truy vấn theo khoảng ngày và viết API REST.");
        list.add(evt3);

        CalendarItem evt4 = new CalendarItem();
        evt4.setId("evt-4");
        evt4.setKind("task");
        evt4.setTitle("Nộp báo cáo kiểm thử ASM 1");
        evt4.setCalendarId("cal-tasks");
        evt4.setStartDate(addDays(todayStr, 1));
        evt4.setEndDate(addDays(todayStr, 1));
        evt4.setStartTime("11:00");
        evt4.setEndTime("12:00");
        evt4.setRecurrence("none");
        evt4.setReminders(List.of(30));
        evt4.setAvailability("busy");
        evt4.setVisibility("default");
        evt4.setDescription("Kiểm tra lại đủ 15 test case cho 3 chức năng trước khi nộp.");
        evt4.setCompleted(false);
        list.add(evt4);

        CalendarItem evt5 = new CalendarItem();
        evt5.setId("evt-5");
        evt5.setKind("event");
        evt5.setTitle("Họp đồng bộ đầu tuần");
        evt5.setCalendarId("cal-work");
        evt5.setStartDate(mon);
        evt5.setEndDate(mon);
        evt5.setStartTime("08:30");
        evt5.setEndTime("09:30");
        evt5.setRecurrence("weekly");
        evt5.setLocation("Trực tuyến");
        evt5.setVideoLink("https://meet.google.com/abc-sync-mon");
        evt5.setGuests(List.of("team@company.vn"));
        evt5.setReminders(List.of(10));
        evt5.setAvailability("busy");
        evt5.setVisibility("default");
        evt5.setDescription("Cập nhật mục tiêu tuần mới và các đầu việc cần phối hợp.");
        list.add(evt5);

        CalendarItem evt6 = new CalendarItem();
        evt6.setId("evt-6");
        evt6.setKind("event");
        evt6.setTitle("Hẹn cà phê & đọc sách cuối tuần");
        evt6.setCalendarId("cal-personal");
        evt6.setColorOverride("#F97316");
        evt6.setStartDate(addDays(mon, 5));
        evt6.setEndDate(addDays(mon, 5));
        evt6.setStartTime("09:30");
        evt6.setEndTime("11:30");
        evt6.setRecurrence("none");
        evt6.setLocation("The Coffee House — Hoàn Kiếm");
        evt6.setGuests(List.of("hoang.le@gmail.com"));
        evt6.setReminders(List.of(30));
        evt6.setAvailability("free");
        evt6.setVisibility("default");
        evt6.setDescription("Đọc nốt 2 chương cuối và tổng kết kế hoạch tháng 12.");
        list.add(evt6);

        CalendarItem evt7 = new CalendarItem();
        evt7.setId("evt-7");
        evt7.setKind("event");
        evt7.setTitle("Lễ Giáng Sinh");
        evt7.setCalendarId("cal-holidays");
        evt7.setStartDate("2026-12-25");
        evt7.setEndDate("2026-12-25");
        evt7.setStartTime("08:00");
        evt7.setEndTime("09:00");
        evt7.setRecurrence("yearly");
        evt7.setAvailability("free");
        evt7.setVisibility("public");
        evt7.setDescription("Ngày lễ Giáng Sinh hằng năm.");
        list.add(evt7);

        CalendarItem evt8 = new CalendarItem();
        evt8.setId("evt-8");
        evt8.setKind("event");
        evt8.setTitle("Standup nhanh chốt đầu việc sáng");
        evt8.setCalendarId("cal-work");
        evt8.setColorOverride("#0284C7");
        evt8.setStartDate(todayStr);
        evt8.setEndDate(todayStr);
        evt8.setStartTime("11:00");
        evt8.setEndTime("11:30");
        evt8.setRecurrence("none");
        evt8.setLocation("Phòng họp nhỏ B1");
        evt8.setVideoLink("https://meet.google.com/std-fast-30m");
        evt8.setReminders(List.of(5));
        evt8.setAvailability("busy");
        evt8.setVisibility("default");
        evt8.setDescription("Đồng bộ nhanh tiến độ trong 30 phút đầu giờ trưa.");
        list.add(evt8);

        return list;
    }

    public static List<CalendarItem> createWelcomeItems(String todayStr) {
        List<CalendarItem> list = new ArrayList<>();

        CalendarItem welcome = new CalendarItem();
        welcome.setId("evt-welcome");
        welcome.setKind("event");
        welcome.setTitle("Chào mừng bạn đến với FlowPlan Studio");
        welcome.setCalendarId("cal-personal");
        welcome.setStartDate(todayStr);
        welcome.setEndDate(todayStr);
        welcome.setStartTime("09:00");
        welcome.setEndTime("10:00");
        welcome.setRecurrence("none");
        welcome.setLocation("Không gian lịch cá nhân của bạn");
        welcome.setReminders(List.of(15));
        welcome.setAvailability("free");
        welcome.setVisibility("default");
        welcome.setDescription(
                "Nhấn phím Q để gõ lịch nhanh bằng tiếng Việt, kéo dọc trên lưới để tạo sự kiện hoặc mở Phòng Tập Trung Sâu 3D.");
        list.add(welcome);

        CalendarItem holiday = new CalendarItem();
        holiday.setId("evt-holiday-xmas");
        holiday.setKind("event");
        holiday.setTitle("Lễ Giáng Sinh");
        holiday.setCalendarId("cal-holidays");
        holiday.setStartDate("2026-12-25");
        holiday.setEndDate("2026-12-25");
        holiday.setStartTime("08:00");
        holiday.setEndTime("09:00");
        holiday.setRecurrence("yearly");
        holiday.setAvailability("free");
        holiday.setVisibility("public");
        holiday.setDescription("Ngày lễ Giáng Sinh hằng năm.");
        list.add(holiday);

        return list;
    }

    // Dữ liệu mẫu chỉ cần cộng ngày; tự tính ở đây để repository không phụ thuộc tầng service (ARCH-03).
    private static String addDays(String isoDate, int days) {
        return LocalDate.parse(isoDate.trim()).plusDays(days).toString();
    }

    private static String startOfWeek(String isoDate) {
        LocalDate date = LocalDate.parse(isoDate.trim());
        return date.minusDays(date.getDayOfWeek().getValue() - DayOfWeek.MONDAY.getValue())
                .toString();
    }
}
