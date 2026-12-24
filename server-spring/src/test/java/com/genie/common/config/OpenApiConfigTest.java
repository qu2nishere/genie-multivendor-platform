package com.genie.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Hai kiểu dữ liệu trùng tên trong bản mô tả API thì kiểu này đè kiểu kia và Swagger ghi sai thân yêu cầu. */
class OpenApiConfigTest {

    @Test
    void everyRecordGetsItsOwnSchemaName() {
        OpenApiConfig.NestedTypeNames names = new OpenApiConfig.NestedTypeNames();
        Map<String, List<String>> byName = new ClassFileImporter().withImportOption(new ImportOption.DoNotIncludeTests())
                .importPackages("com.genie").stream()
                .filter(JavaClass::isRecord)
                .collect(Collectors.groupingBy(c -> names.getNameOfClass(c.reflect()),
                        Collectors.mapping(JavaClass::getName, Collectors.toList())));
        assertThat(byName.size()).isGreaterThan(300);
        assertThat(byName.values().stream().filter(l -> l.size() > 1).toList()).isEmpty();
    }
}
