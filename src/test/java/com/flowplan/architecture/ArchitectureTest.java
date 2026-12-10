package com.flowplan.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.GeneralCodingRules.ACCESS_STANDARD_STREAMS;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

/**
 * ARCH-03: luật phân tầng của kiến trúc hiện tại (docs/ARCHITECTURE.md), chạy trong {@code mvn verify} để code không
 * xấu đi. ARCH-06 sẽ siết lại khi chuyển sang chia gói theo tính năng.
 */
public class ArchitectureTest {

    private JavaClasses mainClasses;

    @BeforeClass
    public void importMainClasses() {
        mainClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.flowplan");
    }

    @Test(description = "ARCH-03: servlet → service → repository, không gọi ngược chiều")
    public void layersOnlyDependDownwards() {
        ArchRule rule = layeredArchitecture()
                .consideringOnlyDependenciesInLayers()
                .layer("Bootstrap")
                .definedBy("com.flowplan", "com.flowplan.config..")
                .layer("Web")
                .definedBy("com.flowplan.servlet..", "com.flowplan.filter..", "com.flowplan.web..")
                .layer("Service")
                .definedBy("com.flowplan.service..")
                .layer("Repository")
                .definedBy("com.flowplan.repository..")
                .layer("Model")
                .definedBy("com.flowplan.model..")
                .whereLayer("Bootstrap")
                .mayNotBeAccessedByAnyLayer()
                .whereLayer("Web")
                .mayOnlyBeAccessedByLayers("Bootstrap")
                .whereLayer("Service")
                .mayOnlyBeAccessedByLayers("Bootstrap", "Web")
                .whereLayer("Repository")
                .mayOnlyBeAccessedByLayers("Bootstrap", "Service")
                .whereLayer("Model")
                .mayOnlyBeAccessedByLayers("Bootstrap", "Web", "Service", "Repository");
        rule.check(mainClasses);
    }

    @Test(description = "ARCH-03: không có phụ thuộc vòng giữa các gói")
    public void noPackageCycles() {
        slices().matching("com.flowplan.(*)..").should().beFreeOfCycles().check(mainClasses);
    }

    @Test(description = "ARCH-02/03: mã chính nhận phụ thuộc qua constructor, không gọi AppContext.getInstance()")
    public void noServiceLocator() {
        noClasses()
                .should()
                .callMethod("com.flowplan.config.AppContext", "getInstance")
                .because("phụ thuộc được truyền qua constructor từ composition root (ARCH-02)")
                .check(mainClasses);
    }

    @Test(description = "ARCH-01/03: chỉ AppConfig đọc biến môi trường")
    public void onlyAppConfigReadsEnvironment() {
        noClasses()
                .that()
                .doNotHaveFullyQualifiedName("com.flowplan.config.AppConfig")
                .and()
                .doNotHaveFullyQualifiedName("com.flowplan.FlowPlanServer")
                .should()
                .callMethod(System.class, "getenv")
                .orShould()
                .callMethod(System.class, "getenv", String.class)
                .because("cấu hình được đọc một lần vào AppConfig (ARCH-01)")
                .check(mainClasses);
    }

    @Test(description = "BUG-05/03: không lấy giờ hệ thống trực tiếp, dùng UserTime hoặc Clock truyền vào")
    public void noImplicitSystemClock() {
        noClasses()
                .should()
                .callMethod(LocalDate.class, "now")
                .orShould()
                .callMethod(LocalDateTime.class, "now")
                .orShould()
                .callMethod(LocalTime.class, "now")
                .because("container chạy UTC sẽ lệch ngày với người dùng Việt Nam (BUG-05)")
                .check(mainClasses);
    }

    @Test(description = "ARCH-04: ghi log qua SLF4J, không dùng System.out / System.err hay java.util.logging")
    public void logThroughSlf4j() {
        noClasses()
                .that()
                .doNotHaveFullyQualifiedName("com.flowplan.FlowPlanServer")
                .should(ACCESS_STANDARD_STREAMS)
                .because("chỉ FlowPlanServer.main được in lỗi cấu hình ra stderr, khi Logback có thể chưa dùng được")
                .check(mainClasses);
        NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING.check(mainClasses);
    }
}
