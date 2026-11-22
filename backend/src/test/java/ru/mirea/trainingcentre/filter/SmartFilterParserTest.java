package ru.mirea.trainingcentre.filter;

import org.junit.jupiter.api.Test;
import ru.mirea.trainingcentre.domain.ApplicationStatus;
import ru.mirea.trainingcentre.domain.PriorityLevel;
import ru.mirea.trainingcentre.error.BadRequestException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SmartFilterParserTest {
    private final SmartFilterParser parser = new SmartFilterParser();

    @Test
    void parsesMixedSmartQuery() {
        ApplicationFilter result = parser.parse(
                "Иванов курс:JAVA-DEV часы>=72 платная:да приоритет:высокий тег:срочно");
        assertThat(result.freeText()).isEqualTo("Иванов");
        assertThat(result.course()).isEqualTo("JAVA-DEV");
        assertThat(result.status()).isNull();
        assertThat(result.paid()).isTrue();
        assertThat(result.priority()).isEqualTo(PriorityLevel.HIGH);
        assertThat(result.tag()).isEqualTo("срочно");
        assertThat(result.archived()).isFalse();
        assertThat(result.hours()).hasSize(1);
    }

    @Test
    void supportsQuotedFreeTextAndStatus() {
        ApplicationFilter result = parser.parse("\"Иван Иванов\" статус:на_рассмотрении архив:все");
        assertThat(result.freeText()).isEqualTo("Иван Иванов");
        assertThat(result.status()).isEqualTo(ApplicationStatus.UNDER_REVIEW);
        assertThat(result.archived()).isNull();
    }

    @Test
    void parsesHoursComparison() {
        ApplicationFilter result = parser.parse("часы<40");
        assertThat(result.hours()).hasSize(1);
        assertThat(result.hours().get(0).value()).isEqualByComparingTo("40");
    }

    @Test
    void rejectsOutOfRangeHours() {
        assertThatThrownBy(() -> parser.parse("часы>1000"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void rejectsUnknownStatus() {
        assertThatThrownBy(() -> parser.parse("статус:непонятно"))
                .isInstanceOf(BadRequestException.class);
    }
}
