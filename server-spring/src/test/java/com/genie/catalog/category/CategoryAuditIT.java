package com.genie.catalog.category;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;

/** Nhật ký cây danh mục và khóa sửa / xóa nhật ký (UC-ADM-07, UC-CAT-14, 15, 17; plan 2026-12-23 rà soát F04). */
class CategoryAuditIT extends CategoryITSupport {

    private static final String BASE = "/api/v1/admin/categories";

    /** Nhật ký của một đối tượng, cũ trước; không tính COMMISSION_UPDATED. */
    private List<String> actions(long id) {
        return jdbc.queryForList("SELECT action_type FROM system_logs WHERE reference_id = ? AND action_type LIKE 'CATEGORY_%' "
                + "ORDER BY created_at, id", String.class, String.valueOf(id));
    }

    private String lastDetails(long id, String action) {
        return jdbc.queryForObject("SELECT details FROM system_logs WHERE reference_id = ? AND action_type = ? "
                + "ORDER BY created_at DESC LIMIT 1", String.class, String.valueOf(id), action);
    }

    @Test
    void everyCategoryChangeLeavesExactlyOneLine() throws Exception {
        String admin = adminToken();
        String w = word();
        long root = createCategory(admin, "Gốc " + w, null);
        long id = createCategory(admin, "Cũ " + w, null);
        assertThat(actions(id)).containsExactly("CATEGORY_CREATED");
        Map<String, Object> row = jdbc.queryForMap("SELECT user_email, user_role, ip_address, status FROM system_logs "
                + "WHERE reference_id = ? AND action_type = 'CATEGORY_CREATED'", String.valueOf(id));
        assertThat(row).containsEntry("user_email", "yen.dh@genie.example").containsEntry("status", "SUCCESS");
        assertThat(row.get("ip_address")).isNotNull();

        assertThat(status(send("PATCH", BASE + "/" + id, admin, "{\"name\":\"Mới " + w + "\",\"parent_id\":" + root + "}")))
                .isEqualTo(200);
        assertThat(actions(id)).containsExactly("CATEGORY_CREATED", "CATEGORY_UPDATED");
        String details = lastDetails(id, "CATEGORY_UPDATED");
        assertThat((String) JsonPath.read(details, "$.changes.name.from")).isEqualTo("Cũ " + w);
        assertThat((String) JsonPath.read(details, "$.changes.name.to")).isEqualTo("Mới " + w);
        assertThat((String) JsonPath.read(details, "$.changes.parent.from")).isEqualTo("null");
        assertThat((String) JsonPath.read(details, "$.changes.parent.to")).isEqualTo("Gốc " + w + " (#" + root + ")");
        Map<String, Object> changes = JsonPath.read(details, "$.changes");
        assertThat(changes).containsOnlyKeys("name", "parent");

        // lưu lại y nguyên → không thêm dòng
        send("PATCH", BASE + "/" + id, admin, "{\"name\":\"Mới " + w + "\",\"is_active\":true}");
        assertThat(actions(id)).hasSize(2);

        send("PATCH", BASE + "/" + id, admin, "{\"is_active\":false}");
        send("PATCH", BASE + "/" + id, admin, "{\"is_active\":true}");
        assertThat(status(send("DELETE", BASE + "/" + id, admin, null))).isEqualTo(204);
        assertThat(actions(id)).containsExactlyInAnyOrder("CATEGORY_CREATED", "CATEGORY_UPDATED", "CATEGORY_DEACTIVATED",
                "CATEGORY_ACTIVATED", "CATEGORY_DELETED");
        assertThat((String) JsonPath.read(lastDetails(id, "CATEGORY_DELETED"), "$.target_label")).isEqualTo("Mới " + w);
    }

    @Test
    void rejectedChangesLeaveNoLine() throws Exception {
        String admin = adminToken();
        String w = word();
        long parent = createCategory(admin, "Có con " + w, null);
        long child = createCategory(admin, "Con " + w, parent);
        assertThat(status(send("DELETE", BASE + "/" + parent, admin, null))).isEqualTo(409);
        assertThat(status(send("PATCH", BASE + "/" + parent, admin, "{\"parent_id\":" + child + "}"))).isEqualTo(422);
        assertThat(status(send("PATCH", BASE + "/" + child, staffToken("MANAGE_CATALOG"),
                "{\"name\":\"Đổi " + w + "\",\"commission_rate\":7}"))).isEqualTo(403);
        assertThat(actions(parent)).containsExactly("CATEGORY_CREATED");
        assertThat(actions(child)).containsExactly("CATEGORY_CREATED");
    }

    @Test
    void attributeChangesAreLoggedOnTheCategory() throws Exception {
        String admin = adminToken();
        long id = createCategory(admin, "Thuộc tính " + word(), null);
        String attrs = BASE + "/" + id + "/attributes";
        String body = "{\"code\":\"color\",\"name\":\"Màu\",\"data_type\":\"ENUM\",\"values\":[\"Đỏ\"]}";
        assertThat(status(send("POST", attrs, admin, body))).isEqualTo(201);
        assertThat(status(send("POST", attrs, admin, body))).isEqualTo(409);
        send("PUT", attrs + "/color", admin, "{\"name\":\"Màu\",\"values\":[\"Đỏ\",\"Xanh\"]}");
        send("PUT", attrs + "/color", admin, "{\"name\":\"Màu\",\"values\":[\"Đỏ\",\"Xanh\"]}");
        send("PATCH", attrs + "/color", admin, "{\"is_active\":false}");

        List<String> logs = jdbc.queryForList("SELECT details FROM system_logs WHERE reference_id = ? "
                + "AND action_type = 'CATEGORY_ATTRIBUTE_CHANGED'", String.class, String.valueOf(id));
        assertThat(logs).hasSize(3);
        assertThat(logs).anySatisfy(d -> assertThat((String) JsonPath.read(d, "$.op")).isEqualTo("CREATE"));
        assertThat(logs).anySatisfy(d -> {
            assertThat((String) JsonPath.read(d, "$.op")).isEqualTo("UPDATE");
            assertThat((String) JsonPath.read(d, "$.changes.values.to")).isEqualTo("[Đỏ, Xanh]");
        });
        assertThat(logs).anySatisfy(d -> assertThat((String) JsonPath.read(d, "$.op")).isEqualTo("DEACTIVATE"));
    }

    /** CSDL từ chối sửa / xóa nhật ký; ghi thêm vẫn chạy. */
    @Test
    void logsCannotBeUpdatedOrDeleted() throws Exception {
        long id = createCategory(adminToken(), "Khóa " + word(), null);
        assertThatThrownBy(() -> jdbc.update("UPDATE system_logs SET status = 'FAILED' WHERE reference_id = ?",
                String.valueOf(id))).isInstanceOf(DataAccessException.class).hasMessageContaining("chỉ ghi thêm");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM system_logs WHERE reference_id = ?", String.valueOf(id)))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("chỉ ghi thêm");
        assertThat(actions(id)).containsExactly("CATEGORY_CREATED");
    }
}
