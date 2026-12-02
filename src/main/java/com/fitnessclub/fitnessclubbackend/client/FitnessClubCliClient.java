package com.fitnessclub.fitnessclubbackend.client;

import com.fasterxml.jackson.databind.JsonNode;

import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Консольный клиент фитнес-клуба: вход, меню по ролям и действия пользователя.
 * С сервером говорит через ApiClient, таблицы рисует ConsoleTable.
 * Права на самом деле проверяет сервер, а меню по ролям нужно только для удобства:
 * чтобы клиент не видел пунктов менеджера, а тренер - пунктов клиента.
 */
public class FitnessClubCliClient {

    private static final String DEFAULT_URL = "http://localhost:8080";
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.uuuu");

    private static final String[] SPECIALIZATIONS = {"STRENGTH", "CARDIO", "YOGA", "CROSSFIT", "BOXING"};
    private static final String[] ACCESS_TYPES = {"GYM_ONLY", "GROUP_1", "GROUP_4", "GROUP_8", "GROUP_12"};
    private static final String[] ROLES = {"CUSTOMER", "TRAINER", "MANAGER", "ADMIN"};

    private final ApiClient api;
    // Console умеет читать ввод в кодировке консоли (важно для русских букв в Windows) и прятать пароль.
    // Если ввод идёт не с клавиатуры (например из файла), console будет null и читаем из System.in
    private final Console console = System.console();
    private final BufferedReader reader =
            new BufferedReader(new InputStreamReader(System.in, Charset.defaultCharset()));

    private String myEmail;
    private String myRole;

    public FitnessClubCliClient(ApiClient api) {
        this.api = api;
    }

    /** Адрес сервера можно передать первым аргументом, по умолчанию http://localhost:8080 */
    public static void main(String[] args) {
        String url = args.length > 0 ? args[0] : DEFAULT_URL;
        new FitnessClubCliClient(new ApiClient(url)).run();
    }

    public void run() {
        System.out.println("=== Клиент фитнес-клуба ===");
        if (!login()) {
            return;
        }
        Map<String, Runnable> menu = buildMenu();
        List<Runnable> actions = new ArrayList<>(menu.values());
        while (true) {
            printMenu(menu);
            long choice = askNumber("Пункт меню");
            if (choice == 0) {
                System.out.println("До свидания!");
                return;
            }
            if (choice < 0 || choice > actions.size()) {
                System.out.println("Нет такого пункта.\n");
                continue;
            }
            execute(actions.get((int) choice - 1));
        }
    }

    // Любая ошибка выбранного действия печатается и возвращает в меню, клиент не закрывается
    private void execute(Runnable action) {
        try {
            action.run();
        } catch (ApiClient.ApiException e) {
            System.out.println("Ошибка: " + e.getMessage());
        } catch (RuntimeException e) {
            System.out.println("Непредвиденная ошибка клиента: " + e);
        }
        System.out.println();
    }

    // ---------- Вход и меню ----------

    private boolean login() {
        while (true) {
            String email = ask("Email (пустая строка - выход)");
            if (email.isEmpty()) {
                return false;
            }
            api.setCredentials(email, askPassword("Пароль"));
            try {
                // Заодно узнаём роль, по ней выбирается меню
                JsonNode me = api.get("/api/users/me");
                myEmail = me.path("email").asText();
                myRole = me.path("role").asText();
                System.out.println("Вы вошли как " + fullName(me) + " (" + myRole + ")\n");
                return true;
            } catch (ApiClient.ApiException e) {
                System.out.println("Ошибка: " + e.getMessage());
            }
        }
    }

    private Map<String, Runnable> buildMenu() {
        Map<String, Runnable> menu = new LinkedHashMap<>();
        menu.put("Расписание занятий", () -> printSessions("/api/sessions"));
        switch (myRole) {
            case "CUSTOMER":
                menu.put("Записаться на занятие", this::bookSession);
                menu.put("Мои записи", this::printMyBookings);
                menu.put("Отменить запись", this::cancelBooking);
                menu.put("Мои абонементы", () -> printMemberships(myEmail));
                break;
            case "TRAINER":
                menu.put("Мои занятия", () -> printSessions("/api/sessions/my"));
                menu.put("Кто записан на моё занятие", () -> showBookingsOfSession("/api/sessions/my"));
                menu.put("Отметить посещаемость", this::markAttendance);
                break;
            case "MANAGER":
            case "ADMIN":
                menu.put("Создать занятие", this::createSession);
                menu.put("Отменить занятие", this::cancelSession);
                menu.put("Кто записан на занятие", () -> showBookingsOfSession("/api/sessions"));
                menu.put("Клиенты", () -> printUsers("CUSTOMER"));
                menu.put("Абонементы клиентов", () -> printMemberships(null));
                menu.put("Создать абонемент", this::createMembership);
                if (myRole.equals("ADMIN")) {
                    menu.put("Все пользователи", () -> printUsers(null));
                    menu.put("Создать пользователя", this::createUser);
                }
                break;
            default:
                break;
        }
        return menu;
    }

    private void printMenu(Map<String, Runnable> menu) {
        System.out.println("=== Меню (" + myRole + ") ===");
        int number = 1;
        for (String title : menu.keySet()) {
            System.out.println(number + ". " + title);
            number++;
        }
        System.out.println("0. Выйти");
    }

    // ---------- Действия клиента ----------

    private void bookSession() {
        if (!printSessions("/api/sessions?onlyAvailable=true")) {
            return;
        }
        long sessionId = askId("ID занятия");
        if (sessionId == 0) {
            return;
        }
        JsonNode booking = api.post("/api/bookings", Map.of("sessionId", sessionId));
        System.out.println("Вы записаны на занятие, ID записи: " + booking.path("id").asText());
    }

    private void cancelBooking() {
        if (!printMyBookings()) {
            return;
        }
        long bookingId = askId("ID записи, которую отменить");
        if (bookingId == 0) {
            return;
        }
        api.delete("/api/bookings/" + bookingId);
        System.out.println("Запись отменена, посещение вернулось на абонемент.");
    }

    // ---------- Действия тренера ----------

    // sessionsPath - откуда взять список занятий для выбора: свои у тренера, любые у менеджера
    private void showBookingsOfSession(String sessionsPath) {
        if (!printSessions(sessionsPath)) {
            return;
        }
        long sessionId = askId("ID занятия");
        if (sessionId == 0) {
            return;
        }
        printSessionBookings(sessionId);
    }

    private void markAttendance() {
        if (!printSessions("/api/sessions/my")) {
            return;
        }
        long sessionId = askId("ID занятия");
        if (sessionId == 0 || !printSessionBookings(sessionId)) {
            return;
        }
        long clientId = askId("ID клиента");
        if (clientId == 0) {
            return;
        }
        String status = choose("Что отметить (ATTENDED - пришёл, MISSED - не пришёл)", "ATTENDED", "MISSED");
        api.post("/api/sessions/" + sessionId + "/attendance/" + clientId + "?status=" + status, null);
        System.out.println("Посещаемость отмечена: " + status);
    }

    // ---------- Действия менеджера и администратора ----------

    private void createSession() {
        if (!printUsers("TRAINER")) {
            return;
        }
        long trainerId = askId("ID тренера");
        if (trainerId == 0) {
            return;
        }
        String type = choose("Тип занятия", SPECIALIZATIONS);
        LocalDateTime start = askDateTime("Начало (дд.мм.гггг чч:мм)");
        long minutes = askNumber("Длительность, минут");
        long places = askNumber("Сколько мест");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("trainerId", trainerId);
        body.put("sessionType", type);
        body.put("startTime", start.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        body.put("endTime", start.plusMinutes(minutes).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        body.put("maxParticipants", places);
        JsonNode created = api.post("/api/sessions", body);
        System.out.println("Занятие создано, ID: " + created.path("id").asText());
    }

    private void cancelSession() {
        if (!printSessions("/api/sessions")) {
            return;
        }
        long sessionId = askId("ID занятия, которое отменить");
        if (sessionId == 0) {
            return;
        }
        api.delete("/api/sessions/" + sessionId);
        System.out.println("Занятие отменено, записи клиентов отменены, посещения возвращены.");
    }

    private void createMembership() {
        if (!printUsers("CUSTOMER")) {
            return;
        }
        long clientId = askId("ID клиента");
        if (clientId == 0) {
            return;
        }
        String duration = choose("Срок", "MONTHLY", "YEARLY");
        String access = choose("Доступ", ACCESS_TYPES);
        // Абонемент начинается сегодня; у GYM_ONLY посещений безлимит (-1), у GROUP_N их N
        LocalDate start = LocalDate.now();
        LocalDate end = duration.equals("MONTHLY") ? start.plusMonths(1) : start.plusYears(1);
        int visits = access.equals("GYM_ONLY") ? -1 : Integer.parseInt(access.substring("GROUP_".length()));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("client", Map.of("id", clientId));
        body.put("duration", duration);
        body.put("access", access);
        body.put("visitsLeft", visits);
        body.put("active", true);
        body.put("startDate", start.toString());
        body.put("endDate", end.toString());
        JsonNode created = api.post("/api/memberships", body);
        System.out.println("Абонемент создан, ID: " + created.path("id").asText()
                + ", действует до " + end.format(DATE));
    }

    private void createUser() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("firstName", ask("Имя"));
        body.put("lastName", ask("Фамилия"));
        body.put("email", ask("Email"));
        body.put("password", askPassword("Пароль"));
        String role = choose("Роль", ROLES);
        body.put("role", role);
        if (role.equals("TRAINER")) {
            body.put("specialization", choose("Специализация", SPECIALIZATIONS));
        }
        JsonNode created = api.post("/api/users", body);
        System.out.println("Пользователь создан, ID: " + created.path("id").asText());
    }

    // ---------- Таблицы (каждый метод возвращает false, если показывать нечего) ----------

    private boolean printSessions(String path) {
        ConsoleTable table = new ConsoleTable("ID", "Тип", "Тренер", "Начало", "Конец", "Места", "Статус");
        for (JsonNode session : api.get(path)) {
            table.addRow(
                    session.path("id").asText(),
                    session.path("sessionType").asText(),
                    fullName(session.path("trainer")),
                    formatDateTime(session.path("startTime")),
                    formatDateTime(session.path("endTime")),
                    session.path("currentParticipants").asText() + "/" + session.path("maxParticipants").asText(),
                    session.path("status").asText());
        }
        return show(table, "Занятий нет.");
    }

    private boolean printMyBookings() {
        ConsoleTable table = new ConsoleTable("ID записи", "Занятие", "Тренер", "Начало", "Статус записи");
        for (JsonNode booking : api.get("/api/bookings/my")) {
            JsonNode session = booking.path("session");
            table.addRow(
                    booking.path("id").asText(),
                    session.path("sessionType").asText(),
                    fullName(session.path("trainer")),
                    formatDateTime(session.path("startTime")),
                    booking.path("status").asText());
        }
        return show(table, "Записей нет.");
    }

    private boolean printSessionBookings(long sessionId) {
        ConsoleTable table = new ConsoleTable("ID записи", "ID клиента", "Клиент", "Email", "Статус", "Записан");
        for (JsonNode booking : api.get("/api/bookings/session/" + sessionId)) {
            JsonNode client = booking.path("client");
            table.addRow(
                    booking.path("id").asText(),
                    client.path("id").asText(),
                    fullName(client),
                    client.path("email").asText(),
                    booking.path("status").asText(),
                    formatDateTime(booking.path("bookedAt")));
        }
        return show(table, "На это занятие никто не записан.");
    }

    // onlyEmail - показать абонементы только этого клиента (так работает "Мои абонементы"), null - все
    private boolean printMemberships(String onlyEmail) {
        ConsoleTable table = new ConsoleTable("ID", "Клиент", "Тип", "Осталось", "С", "По", "Активен");
        // Сервер отдаёт абонементы в произвольном порядке (после записи строка "прыгает"), сортируем по ID
        List<JsonNode> memberships = new ArrayList<>();
        api.get("/api/memberships").forEach(memberships::add);
        memberships.sort(Comparator.comparingLong(membership -> membership.path("id").asLong()));
        for (JsonNode membership : memberships) {
            JsonNode client = membership.path("client");
            if (onlyEmail != null && !onlyEmail.equals(client.path("email").asText())) {
                continue;
            }
            table.addRow(
                    membership.path("id").asText(),
                    fullName(client),
                    membership.path("duration").asText() + " / " + membership.path("access").asText(),
                    membership.path("unlimited").asBoolean() ? "безлимит" : membership.path("visitsLeft").asText(),
                    formatDate(membership.path("startDate")),
                    formatDate(membership.path("endDate")),
                    membership.path("active").asBoolean() ? "да" : "нет");
        }
        return show(table, "Абонементов нет.");
    }

    // onlyRole - показать пользователей только с этой ролью, null - всех
    private boolean printUsers(String onlyRole) {
        ConsoleTable table = new ConsoleTable("ID", "Имя", "Email", "Роль");
        for (JsonNode user : api.get("/api/users")) {
            String role = user.path("role").asText();
            if (onlyRole != null && !onlyRole.equals(role)) {
                continue;
            }
            String specialization = user.path("specialization").asText("");
            table.addRow(
                    user.path("id").asText(),
                    fullName(user),
                    user.path("email").asText(),
                    specialization.isEmpty() ? role : role + " (" + specialization + ")");
        }
        return show(table, "Пользователей нет.");
    }

    private boolean show(ConsoleTable table, String emptyMessage) {
        if (table.isEmpty()) {
            System.out.println(emptyMessage);
            return false;
        }
        table.print();
        return true;
    }

    private String fullName(JsonNode user) {
        return user.path("firstName").asText() + " " + user.path("lastName").asText();
    }

    // Сервер присылает время в формате 2026-12-05T18:00:00, на экране показываем 05.12.2026 18:00
    private String formatDateTime(JsonNode value) {
        if (value.isMissingNode() || value.isNull()) {
            return "-";
        }
        return LocalDateTime.parse(value.asText()).format(DATE_TIME);
    }

    private String formatDate(JsonNode value) {
        if (value.isMissingNode() || value.isNull()) {
            return "-";
        }
        return LocalDate.parse(value.asText()).format(DATE);
    }

    // ---------- Ввод с клавиатуры ----------

    private String ask(String prompt) {
        if (console != null) {
            return checkInput(console.readLine("%s: ", prompt)).trim();
        }
        System.out.print(prompt + ": ");
        System.out.flush();
        try {
            return checkInput(reader.readLine()).trim();
        } catch (IOException e) {
            return checkInput(null);
        }
    }

    // Пароль на экране не показывается, если есть настоящая консоль
    private String askPassword(String prompt) {
        if (console == null) {
            return ask(prompt);
        }
        char[] password = console.readPassword("%s: ", prompt);
        return checkInput(password == null ? null : new String(password));
    }

    // Ввод закончился (Ctrl+Z / Ctrl+D) - выходим, иначе программа бы бесконечно просила ввод
    private String checkInput(String line) {
        if (line == null) {
            System.out.println("\nВвод закрыт, выходим.");
            System.exit(0);
        }
        return line;
    }

    private long askNumber(String prompt) {
        while (true) {
            try {
                return Long.parseLong(ask(prompt));
            } catch (NumberFormatException e) {
                System.out.println("Нужно ввести целое число.");
            }
        }
    }

    // ID в базе начинаются с 1, поэтому 0 можно использовать как "передумал, назад"
    private long askId(String prompt) {
        return askNumber(prompt + " (0 - назад)");
    }

    private LocalDateTime askDateTime(String prompt) {
        while (true) {
            try {
                return LocalDateTime.parse(ask(prompt), DATE_TIME);
            } catch (DateTimeParseException e) {
                System.out.println("Неверный формат. Пример: 05.12.2030 18:00");
            }
        }
    }

    // Показывает варианты с номерами и возвращает выбранный
    private String choose(String title, String... options) {
        StringBuilder line = new StringBuilder(title + ":");
        for (int i = 0; i < options.length; i++) {
            line.append("  ").append(i + 1).append(") ").append(options[i]);
        }
        System.out.println(line);
        while (true) {
            long number = askNumber("Номер");
            if (number >= 1 && number <= options.length) {
                return options[(int) number - 1];
            }
            System.out.println("Нужно число от 1 до " + options.length);
        }
    }
}