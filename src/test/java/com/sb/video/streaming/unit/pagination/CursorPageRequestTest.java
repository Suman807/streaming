package com.sb.video.streaming.unit.pagination;

import com.sb.video.streaming.pagination.CursorPageRequest;
import com.sb.video.streaming.pagination.CursorPageRequest.Position;
import com.sb.video.streaming.pagination.CursorPageRequest.Scope;
import com.sb.video.streaming.pagination.InvalidPageRequestException;
import com.sb.video.streaming.pagination.PageParameters;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CursorPageRequestTest {
    private static final UUID CALLER = UUID.randomUUID();
    private static final UUID TARGET = UUID.randomUUID();

    @Test
    void defaultsToTwentyAndAcceptsTheMaximumPageSize() {
        CursorPageRequest defaults = CursorPageRequest.from(new PageParameters(null, null), Scope.OWN_VIDEOS, CALLER, null);
        assertEquals(20, defaults.size());
        assertNull(defaults.after());
        assertEquals(100, CursorPageRequest.from(new PageParameters("100", null), Scope.OWN_VIDEOS, CALLER, null).size());
    }

    @Test
    void resumesAfterTheLastReturnedRowAndOmitsTheTokenOnTheFinalPage() {
        Position first = new Position(LocalDate.of(2026, 1, 1), UUID.randomUUID());
        Position second = new Position(null, UUID.randomUUID());
        CursorPageRequest request = CursorPageRequest.from(new PageParameters("1", null), Scope.ADMIN_USER_VIDEOS, CALLER, TARGET);

        Page page = request.toPage(List.of(first, second), Position::id, Function.identity(), Page::new);
        assertEquals(List.of(first.id()), page.ids());
        assertNotNull(page.nextToken());

        PageParameters continuation = new PageParameters("1", page.nextToken());
        CursorPageRequest next = CursorPageRequest.from(continuation, Scope.ADMIN_USER_VIDEOS, CALLER, TARGET);
        assertEquals(first, next.after());
        assertEquals(new Page(List.of(second.id()), null),
                next.toPage(List.of(second), Position::id, Function.identity(), Page::new));
        assertThrows(InvalidPageRequestException.class,
                () -> CursorPageRequest.from(continuation, Scope.ADMIN_USER_VIDEOS, CALLER, UUID.randomUUID()));
        assertThrows(InvalidPageRequestException.class,
                () -> CursorPageRequest.from(continuation, Scope.ADMIN_USER_VIDEOS, UUID.randomUUID(), TARGET));
        assertThrows(InvalidPageRequestException.class,
                () -> CursorPageRequest.from(continuation, Scope.ADMIN_VIDEOS, CALLER, null));
    }

    @Test
    void resumesUserPaginationWithoutADate() {
        Position first = new Position(null, UUID.randomUUID());
        Position second = new Position(null, UUID.randomUUID());
        CursorPageRequest request = CursorPageRequest.from(new PageParameters("1", null), Scope.ADMIN_USERS, CALLER, null);
        Page page = request.toPage(List.of(first, second), Position::id, Function.identity(), Page::new);

        CursorPageRequest next = CursorPageRequest.from(new PageParameters("1", page.nextToken()), Scope.ADMIN_USERS, CALLER, null);
        assertEquals(first, next.after());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "0", "101", "1.5"})
    void rejectsInvalidPageSizes(String size) {
        assertThrows(InvalidPageRequestException.class,
                () -> CursorPageRequest.from(new PageParameters(size, null), Scope.OWN_VIDEOS, CALLER, null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "!", "MQ"})
    void rejectsMalformedTokens(String token) {
        assertThrows(InvalidPageRequestException.class,
                () -> CursorPageRequest.from(new PageParameters(null, token), Scope.OWN_VIDEOS, CALLER, null));
    }

    private record Page(List<UUID> ids, String nextToken) {}
}
