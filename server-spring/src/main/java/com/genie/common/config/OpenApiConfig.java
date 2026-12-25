package com.genie.common.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.common.security.ClientInfo;
import io.swagger.v3.core.jackson.ModelResolver;
import io.swagger.v3.core.jackson.TypeNameResolver;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Bản mô tả API ({@code /v3/api-docs}, Swagger) phải đúng với JSON thật (plan 2026-12-23 T08.03):
 * tên trường snake_case như {@link JacksonConfig}; kiểu lồng mang tên lớp chứa nó — nếu không, các {@code Row}, {@code View},
 * {@code CreateBody} của nhiều module đè lên nhau; {@link ClientInfo} do máy chủ tự lấy, không phải tham số của người gọi.
 */
@Configuration
public class OpenApiConfig {

    static {
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(ClientInfo.class);
    }

    /** Dùng bản sao vì ModelResolver gắn thêm module đọc chú thích Swagger vào ObjectMapper được trao. */
    @Bean
    ModelResolver genieModelResolver(ObjectMapper mapper) {
        return new ModelResolver(mapper.copy(), new NestedTypeNames());
    }

    /** {@code SettlementService.View} → {@code SettlementServiceView}. */
    static class NestedTypeNames extends TypeNameResolver {

        @Override
        protected String getNameOfClass(Class<?> cls) {
            Class<?> outer = cls.getEnclosingClass();
            return outer == null ? cls.getSimpleName() : getNameOfClass(outer) + cls.getSimpleName();
        }
    }
}
