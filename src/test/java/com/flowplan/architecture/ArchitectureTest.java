package com.flowplan.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.GeneralCodingRules.ACCESS_STANDARD_STREAMS;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;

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
 * ARCH-03/06: luật kiến trúc (docs/ARCHITECTURE.md), chạy trong {@code mvn verify} để code không xấu đi. Code chia
 * theo tính năng auth, schedule, assistant; mỗi tính năng có web, application, domain, infrastructure. Gói shared
 * chứa phần dùng chung và không biết tới tính năng nào.
 */
public class ArchitectureTest {

    private JavaClasses mainClasses;

    @BeforeClass
    public void importMainClasses() {
        mainClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.flowplan");
    }

    @Test(description = "ARCH-06: trong mỗi tính năng web → application → domain, infrastructure → domain")
    public void featureLayersOnlyDependDownwards() {
        ArchRule rule = layeredArchitecture()
                .consideringOnlyDependenciesInLayers()
                .layer("Bootstrap")
                .definedBy("com.flowplan", "com.flowplan.config..")
                .layer("Web")
                .definedBy("com.flowplan.*.web..")
                .layer("Application")
                .definedBy("com.flowplan.*.application..")
                .layer("Domain")
                .definedBy("com.flowplan.*.domain..")
                .layer("Infrastructure")
                .definedBy("com.flowplan.*.infrastructure..", "com.flowplan.persistence..")
                .whereLayer("Bootstrap")
                .mayNotBeAccessedByAnyLayer()
                .whereLayer("Web")
                .mayOnlyBeAccessedByLayers("Bootstrap")
                .whereLayer("Application")
                .mayOnlyBeAccessedByLayers("Bootstrap", "Web")
                .whereLayer("Infrastructure")
                .mayOnlyBeAccessedByLayers("Bootstrap")
                .whereLayer("Domain")
                .mayOnlyBeAccessedByLayers("Bootstrap", "Web", "Application", "Infrastructure");
        rule.check(mainClasses);
    }

    @Test(description = "ARCH-06: domain không biết tới HTTP, servlet hay JDBC")
    public void domainIsFrameworkFree() {
        noClasses()
                .that()
                .resideInAPackage("com.flowplan.*.domain..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage("jakarta..", "java.sql..", "javax.sql..", "com.zaxxer..")
                .check(mainClasses);
    }

    @Test(description = "ARCH-06: shared dùng chung, không phụ thuộc tính năng hay composition root")
    public void sharedDoesNotDependOnFeatures() {
        noClasses()
                .that()
                .resideInAPackage("com.flowplan.shared..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "com.flowplan.auth..",
                        "com.flowplan.schedule..",
                        "com.flowplan.assistant..",
                        "com.flowplan.persistence..",
                        "com.flowplan.config..")
                .check(mainClasses);
    }

    @Test(description = "ARCH-06/10: tính năng schedule không phụ thuộc auth hay assistant")
    public void scheduleIsIndependentOfOtherFeatures() {
        noClasses()
                .that()
                .resideInAPackage("com.flowplan.schedule..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage("com.flowplan.auth..", "com.flowplan.assistant..")
                .check(mainClasses);
    }

    @Test(description = "ARCH-10: chỉ filter xác thực đọc token; servlet và route lấy người dùng từ request")
    public void onlyAuthenticationFilterReadsTokens() {
        noClasses()
                .that()
                .doNotHaveFullyQualifiedName("com.flowplan.auth.web.AuthenticationFilter")
                .should()
                .callMethod(
                        "com.flowplan.auth.application.AuthService",
                        "authenticateRequest",
                        "jakarta.servlet.http.HttpServletRequest")
                .because("xác thực làm một lần trong filter, servlet không tự kiểm tra (ARCH-10)")
                .check(mainClasses);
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

    @Test(description = "ARCH-12: chỉ còn servlet chung trong shared.http; tính năng khai báo route cho /api/v1")
    public void featuresDoNotDeclareServlets() {
        ArchRule rule = noClasses()
                .that()
                .resideOutsideOfPackage("com.flowplan.shared.http..")
                .should()
                .beAssignableTo(jakarta.servlet.http.HttpServlet.class)
                .because("API cũ đã bị xóa (ARCH-12); endpoint mới là route trong *Routes của tính năng");
        rule.check(mainClasses);
    }
}
