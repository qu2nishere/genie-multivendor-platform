package com.genie.admin.users.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.genie.auth.profile.application.MemberDirectory;
import com.genie.auth.profile.application.MemberDirectory.Member;
import com.genie.auth.profile.application.UserFacade;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

/** Lưu / tách lý do khóa (plan B1 D11) và ánh xạ trạng thái API 11.13. */
class UserAdminServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-06-08T07:00:00Z");

    private static Member member(String status, OffsetDateTime lockedUntil, OffsetDateTime suspendedUntil) {
        return new Member(1, "a@genie.test", "CUSTOMER", status, lockedUntil, suspendedUntil, null, "A", null);
    }

    @Test
    void reasonRoundTrip() {
        assertThat(UserAdminService.formatReason("FRAUD", null)).isEqualTo("FRAUD");
        assertThat(UserAdminService.formatReason("OTHER", "Lừa đảo")).isEqualTo("OTHER: Lừa đảo");
        assertThat(UserAdminService.parseReason("FRAUD")).containsExactly("FRAUD", null);
        assertThat(UserAdminService.parseReason("OTHER: Lừa đảo: qua chat")).containsExactly("OTHER", "Lừa đảo: qua chat");
        // lý do chữ tự do từ trước (vd khóa nhân viên) → OTHER + nguyên văn
        assertThat(UserAdminService.parseReason("Vi phạm chính sách")).containsExactly("OTHER", "Vi phạm chính sách");
        assertThat(UserAdminService.parseReason(null)).containsExactly("OTHER", null);
    }

    @Test
    void statusMapping() {
        assertThat(UserAdminService.statusOf(member("ACTIVE", null, null), NOW)).isEqualTo("ACTIVE");
        assertThat(UserAdminService.statusOf(member("SUSPENDED", null, NOW.plusDays(7)), NOW)).isEqualTo("SUSPENDED");
        assertThat(UserAdminService.statusOf(member("SUSPENDED", null, null), NOW)).isEqualTo("LOCKED");
        assertThat(UserAdminService.statusOf(member("LOCKED", null, null), NOW)).isEqualTo("LOCKED");
        assertThat(UserAdminService.statusOf(member("ACTIVE", NOW.plusMinutes(5), null), NOW)).isEqualTo("LOCKED");
        assertThat(UserAdminService.statusOf(member("ACTIVE", NOW.minusMinutes(5), null), NOW)).isEqualTo("ACTIVE");
    }

    /** Trang 20 người: mỗi nguồn đếm chỉ bị hỏi một lần với cả 20 id, và hai nguồn cảnh báo được cộng lại (N05.05). */
    @Test
    void countsAreFetchedOncePerPageAndWarningsAreSummed() {
        List<Member> members = LongStream.rangeClosed(1, 20).mapToObj(i -> new Member(i, i + "@genie.test", "CUSTOMER",
                "ACTIVE", null, null, null, "A", null)).toList();
        MemberDirectory directory = mock(MemberDirectory.class);
        when(directory.search(any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new MemberDirectory.MemberPage(members, 20, Map.of()));
        UserOrderStats orders = mock(UserOrderStats.class);
        when(orders.orderCounts(any())).thenReturn(Map.of(7L, 3));
        UserWarningStats reviews = mock(UserWarningStats.class);
        when(reviews.warningCounts(any())).thenReturn(Map.of(7L, 2));
        UserWarningStats disputes = mock(UserWarningStats.class);
        when(disputes.warningCounts(any())).thenReturn(Map.of(7L, 1, 9L, 4));

        var rows = new UserAdminService(directory, mock(UserFacade.class), provider(orders), List.of(reviews, disputes),
                provider(null), Clock.fixed(NOW.toInstant(), ZoneOffset.UTC)).list(null, null, null, null).page().getContent();

        assertThat(rows.get(6)).extracting(PlatformUserView::orderCount, PlatformUserView::warningCount).containsExactly(3, 3);
        assertThat(rows.get(8)).extracting(PlatformUserView::orderCount, PlatformUserView::warningCount).containsExactly(0, 4);
        List<Long> ids = members.stream().map(Member::id).toList();
        verify(orders, times(1)).orderCounts(ids);
        verify(reviews, times(1)).warningCounts(ids);
        verify(disputes, times(1)).warningCounts(ids);
    }

    @SuppressWarnings("unchecked")
    private static <T> ObjectProvider<T> provider(T bean) {
        ObjectProvider<T> p = mock(ObjectProvider.class);
        when(p.getIfAvailable()).thenReturn(bean);
        return p;
    }
}
