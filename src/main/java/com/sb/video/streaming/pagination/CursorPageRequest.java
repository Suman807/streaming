package com.sb.video.streaming.pagination;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;

public record CursorPageRequest(int size, Scope scope, UUID callerId, UUID targetUserId, Position after) {
    private static final String TOKEN_VERSION = "1";
    private static final int MAX_TOKEN_LENGTH = 256;
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    public static CursorPageRequest from(PageParameters parameters, Scope scope, UUID callerId, UUID targetUserId) {
        int size = parseSize(parameters.pageSize());
        String token = parameters.pageToken();
        Position after = token == null ? null : decode(token, scope, callerId, targetUserId);
        return new CursorPageRequest(size, scope, callerId, targetUserId, after);
    }

    public <T, R, P> P toPage(List<T> rows, Function<T, R> mapItem, Function<T, Position> positionOf,
                             BiFunction<List<R>, String, P> createPage) {
        List<T> pageRows = rows.subList(0, Math.min(size, rows.size()));
        String nextPageToken = rows.size() > size ? encode(positionOf.apply(pageRows.getLast())) : null;
        return createPage.apply(pageRows.stream().map(mapItem).toList(), nextPageToken);
    }

    private static int parseSize(String rawSize) {
        if (rawSize == null) {
            return DEFAULT_SIZE;
        }

        if (rawSize.matches("[0-9]{1,3}")) {
            int size = Integer.parseInt(rawSize);
            if (size >= 1 && size <= MAX_SIZE) {
                return size;
            }
        }
        throw new InvalidPageRequestException("pageSize must be an integer between 1 and 100");
    }

    private String encode(Position position) {
        String payload = String.join("|", TOKEN_VERSION, scope.name(), callerId.toString(),
                optionalValue(targetUserId), optionalValue(position.date()), position.id().toString());
        return Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8));
    }

    private static Position decode(String token, Scope scope, UUID callerId, UUID targetUserId) {
        if (token.isEmpty() || token.length() > MAX_TOKEN_LENGTH) {
            throw invalidToken();
        }

        try {
            String payload = new String(Base64.getUrlDecoder().decode(token), StandardCharsets.UTF_8);
            String[] fields = payload.split("\\|", -1);
            if (fields.length != 6 || !TOKEN_VERSION.equals(fields[0]) || !scope.name().equals(fields[1])
                    || !callerId.toString().equals(fields[2]) || !optionalValue(targetUserId).equals(fields[3])) {
                throw invalidToken();
            }

            LocalDate date = fields[4].isEmpty() ? null : LocalDate.parse(fields[4]);
            UUID id = UUID.fromString(fields[5]);
            if (!id.toString().equals(fields[5]) || (scope == Scope.ADMIN_USERS && date != null)) {
                throw invalidToken();
            }
            return new Position(date, id);
        } catch (IllegalArgumentException | DateTimeParseException ex) {
            throw invalidToken();
        }
    }

    private static String optionalValue(Object value) {
        return value == null ? "" : value.toString();
    }

    private static InvalidPageRequestException invalidToken() {
        return new InvalidPageRequestException("Invalid pageToken for this list");
    }

    public enum Scope {
        OWN_VIDEOS, ADMIN_VIDEOS, ADMIN_USER_VIDEOS, ADMIN_USERS
    }

    public record Position(LocalDate date, UUID id) {}
}
