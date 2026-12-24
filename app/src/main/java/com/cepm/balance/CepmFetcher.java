package com.cepm.balance;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class CepmFetcher {
    private static final String BASE_URL = "https://oficina.cepm.com.do/balance";
    private static final Pattern ROW = Pattern.compile(
            "<td[^>]*>\\s*([^<]*?)\\s*</td>\\s*<td[^>]*>\\s*([^<]*?)\\s*</td>");

    private static final String[] MONTHS_ES = {
            "ene", "feb", "mar", "abr", "may", "jun",
            "jul", "ago", "sep", "oct", "nov", "dic"
    };
    private static final String[] MONTHS_EN = {
            "jan", "feb", "mar", "apr", "may", "jun",
            "jul", "aug", "sep", "oct", "nov", "dec"
    };

    private CepmFetcher() {}

    static final class FetchResult {
        final String balance;
        final String lectura;
        final String corteFull;
        final String corteShort;
        final long corteEpochMs;
        final String datoShort;

        FetchResult(
                String balance,
                String lectura,
                String corteFull,
                String corteShort,
                long corteEpochMs,
                String datoShort) {
            this.balance = balance;
            this.lectura = lectura;
            this.corteFull = corteFull;
            this.corteShort = corteShort;
            this.corteEpochMs = corteEpochMs;
            this.datoShort = datoShort;
        }
    }

    static String buildPageUrl(String meterId) {
        try {
            String encoded = URLEncoder.encode(meterId.trim(), "UTF-8");
            return BASE_URL + "?Medidor=" + encoded + "&btnConsultar=Consultar";
        } catch (Exception e) {
            return BASE_URL + "?Medidor=" + meterId.trim() + "&btnConsultar=Consultar";
        }
    }

    static FetchResult fetch(String meterId) throws Exception {
        String body = download(buildPageUrl(meterId));

        Map<String, String> rows = new HashMap<>();
        Matcher matcher = ROW.matcher(body);
        while (matcher.find()) {
            rows.put(decode(matcher.group(1)), decode(matcher.group(2)));
        }

        String balance = null;
        String lectura = null;
        String corteRaw = null;
        String fechaRaw = null;
        for (Map.Entry<String, String> entry : rows.entrySet()) {
            String key = entry.getKey().toLowerCase(Locale.ROOT);
            if (key.equals("balance")) {
                balance = entry.getValue();
            } else if (key.equals("lectura")) {
                lectura = entry.getValue();
            } else if (key.startsWith("fecha aproximada")) {
                corteRaw = entry.getValue();
            } else if (key.startsWith("fecha del balance")) {
                fechaRaw = entry.getValue();
            }
        }

        if (balance == null || balance.trim().isEmpty()) {
            throw new IllegalStateException("No se encontró el balance en la página.");
        }

        ParsedDate corte = parseDate(corteRaw);
        ParsedDate dato = parseDate(fechaRaw);

        return new FetchResult(
                cleanUnit(balance),
                cleanUnit(lectura),
                corte.full,
                corte.shortDayMonth,
                corte.epochMs,
                dato.shortWithTime);
    }

    static String formatNowEs() {
        Calendar cal = Calendar.getInstance(TimeZone.getDefault());
        int day = cal.get(Calendar.DAY_OF_MONTH);
        int month = cal.get(Calendar.MONTH);
        int hour = cal.get(Calendar.HOUR_OF_DAY);
        int minute = cal.get(Calendar.MINUTE);
        return String.format(Locale.ROOT, "%d %s %02d:%02d",
                day, MONTHS_ES[month], hour, minute);
    }

    static String formatTodayShortEs() {
        Calendar cal = Calendar.getInstance(TimeZone.getDefault());
        return cal.get(Calendar.DAY_OF_MONTH) + " " + MONTHS_ES[cal.get(Calendar.MONTH)];
    }

    private static String download(String pageUrl) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(pageUrl).openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(15000);
        connection.setRequestProperty("User-Agent",
                "Mozilla/5.0 (Linux; Android)");
        connection.setRequestProperty("Accept", "text/html");
        try {
            int code = connection.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new IllegalStateException("HTTP " + code);
            }
            StringBuilder body = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    connection.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    body.append(line).append('\n');
                }
            }
            return body.toString();
        } finally {
            connection.disconnect();
        }
    }

    private static String cleanUnit(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replaceAll("(?i)\\s*kwh\\s*$", "").trim();
    }

    private static String decode(String raw) {
        return raw.replace("&#243;", "ó")
                .replace("&oacute;", "ó")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .trim();
    }

    private static final class ParsedDate {
        final String full;
        final String shortDayMonth;
        final String shortWithTime;
        final long epochMs;

        ParsedDate(String full, String shortDayMonth, String shortWithTime, long epochMs) {
            this.full = full;
            this.shortDayMonth = shortDayMonth;
            this.shortWithTime = shortWithTime;
            this.epochMs = epochMs;
        }
    }

    private static ParsedDate parseDate(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return new ParsedDate("", "", "", 0L);
        }
        String trimmed = raw.trim();
        String[] parts = trimmed.split("\\s+");
        String[] date = parts[0].split("-");
        if (date.length == 3) {
            try {
                int year = Integer.parseInt(date[0]);
                int month = monthIndex(date[1]);
                int day = Integer.parseInt(date[2]);
                if (month >= 0) {
                    String time = parts.length > 1 ? parts[1] : "";
                    if (time.length() > 5) {
                        time = time.substring(0, 5);
                    }
                    Calendar cal = Calendar.getInstance(TimeZone.getDefault());
                    cal.clear();
                    int hour = 0;
                    int minute = 0;
                    if (!time.isEmpty()) {
                        String[] hm = time.split(":");
                        if (hm.length >= 2) {
                            hour = Integer.parseInt(hm[0]);
                            minute = Integer.parseInt(hm[1]);
                        }
                    }
                    cal.set(year, month, day, hour, minute, 0);

                    String shortDayMonth = day + " " + MONTHS_ES[month];
                    String full = shortDayMonth + " " + year + (time.isEmpty() ? "" : " · " + time);
                    String shortWithTime = shortDayMonth + (time.isEmpty() ? "" : " " + time);
                    return new ParsedDate(full, shortDayMonth, shortWithTime, cal.getTimeInMillis());
                }
            } catch (NumberFormatException ignored) {
                // Usa texto original si no cumple formato esperado.
            }
        }
        return new ParsedDate(trimmed, trimmed, trimmed, 0L);
    }

    private static int monthIndex(String name) {
        if (name == null) {
            return -1;
        }
        String key = name.toLowerCase(Locale.ROOT);
        if (key.length() < 3) {
            return -1;
        }
        key = key.substring(0, 3);
        for (int i = 0; i < 12; i++) {
            if (MONTHS_ES[i].equals(key) || MONTHS_EN[i].equals(key)) {
                return i;
            }
        }
        try {
            int numeric = Integer.parseInt(name.trim());
            if (numeric >= 1 && numeric <= 12) {
                return numeric - 1;
            }
        } catch (NumberFormatException ignored) {
            // No es numérico.
        }
        return -1;
    }
}
