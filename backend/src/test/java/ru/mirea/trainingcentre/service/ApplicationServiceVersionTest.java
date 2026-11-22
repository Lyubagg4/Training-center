package ru.mirea.trainingcentre.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import ru.mirea.trainingcentre.domain.ApplicationStatus;
import ru.mirea.trainingcentre.domain.Role;
import ru.mirea.trainingcentre.domain.TrainingApplication;
import ru.mirea.trainingcentre.domain.UserAccount;
import ru.mirea.trainingcentre.dto.ApplicationDtos.ApplicationRequest;
import ru.mirea.trainingcentre.dto.ApplicationDtos.ApplicationResponse;
import ru.mirea.trainingcentre.repository.ApplicationRepository;
import ru.mirea.trainingcentre.repository.UserAccountRepository;
import ru.mirea.trainingcentre.security.UserPrincipal;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class ApplicationServiceVersionTest {
    @Autowired ApplicationRepository applications;
    @Autowired UserAccountRepository users;
    @Autowired ApplicationService applicationService;

    @AfterEach
    void clean() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createResponseVersionMatchesPersistedState() {
        loginAsAdmin();
        ApplicationResponse created = applicationService.create(request("VER-1", Set.of("тег"), null));
        long persisted = applications.findById(created.id()).map(TrainingApplication::getVersion).orElseThrow();
        assertThat(created.version())
                .as("версия в ответе create должна совпадать с версией в базе")
                .isEqualTo(persisted);
    }

    @Test
    void updateRightAfterCreateSucceedsWithReturnedVersion() {
        loginAsAdmin();
        ApplicationResponse created = applicationService.create(request("VER-2", Set.of("тег"), null));

        ApplicationResponse updated = applicationService.update(created.id(),
                request("VER-2", Set.of("тег", "второй"), created.version()));

        long persisted = applications.findById(created.id()).map(TrainingApplication::getVersion).orElseThrow();
        assertThat(updated.version()).isEqualTo(persisted);
    }

    private static ApplicationRequest request(String number, Set<String> tags, Long version) {
        return new ApplicationRequest(number, "Слушатель Тестов", null, null, null, null,
                ApplicationStatus.NEW, new BigDecimal("10.0"), false, tags, version);
    }

    private void loginAsAdmin() {
        UserAccount user = users.save(new UserAccount(UUID.randomUUID(),
                "version-" + UUID.randomUUID().toString().substring(0, 8) + "@example.org",
                "Version Test", "hash", Set.of(Role.ADMIN)));
        UserPrincipal principal = UserPrincipal.from(user);
        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        principal, null, principal.getAuthorities()));
    }
}
