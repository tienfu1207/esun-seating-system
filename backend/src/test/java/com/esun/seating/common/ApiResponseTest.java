package com.esun.seating.common;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 共用層 - {@link ApiResponse} 工廠方法單元測試。
 */
class ApiResponseTest {

    @Test
    @DisplayName("ok(data)：success=true、message=OK、帶資料")
    void okWithData() {
        ApiResponse<List<String>> resp = ApiResponse.ok(List.of("a", "b"));

        assertThat(resp.isSuccess()).isTrue();
        assertThat(resp.getMessage()).isEqualTo("OK");
        assertThat(resp.getData()).containsExactly("a", "b");
    }

    @Test
    @DisplayName("ok(message, data)：可自訂訊息")
    void okWithMessage() {
        ApiResponse<Void> resp = ApiResponse.ok("座位安排已成功儲存", null);

        assertThat(resp.isSuccess()).isTrue();
        assertThat(resp.getMessage()).isEqualTo("座位安排已成功儲存");
        assertThat(resp.getData()).isNull();
    }

    @Test
    @DisplayName("error(message)：success=false、無資料")
    void error() {
        ApiResponse<Void> resp = ApiResponse.error("座位資料衝突");

        assertThat(resp.isSuccess()).isFalse();
        assertThat(resp.getMessage()).isEqualTo("座位資料衝突");
        assertThat(resp.getData()).isNull();
    }
}
