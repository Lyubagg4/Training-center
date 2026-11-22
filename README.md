# TrainingCentre — Учебный центр

Информационная система учебного центра. Основная сущность — **заявка на обучение**.

- **КР1** — консольное приложение (`org.example.Main`) + PostgreSQL
- **КР2** — настольное JavaFX-приложение (`org.example.fx.TrainingCentreFxApplication`) с подключением к той же базе через JDBC
- **КР3** — REST backend Spring Boot (`backend/`): PostgreSQL, Flyway, Spring Security + JWT, Swagger, Docker Compose, статический web-интерфейс. REST API используется Android-приложением из КР4

## Стек

- КР1/КР2: Java 21 · JavaFX 21 · JDBC · Apache POI
- КР3 backend: Spring Boot 3.5 · Spring Security + JWT · Spring Data JPA · Flyway · PostgreSQL 17 · springdoc-openapi · Commons CSV · Docker Compose

## Структура

| Слой | Пакеты / каталоги |
|---|---|
| View (FXML + CSS) | `src/main/resources/org/example/fx/ui` (FXML-экраны), `src/main/resources/org/example/fx/app.css` |
| Controller / экраны JavaFX | `org.example.fx.ui` |
| Входная точка JavaFX | `org.example.fx.TrainingCentreFxApplication`, лаунчер — `org.example.fx.TrainingCentreLauncher` |
| Сборка сервисов для экранов | `org.example.fx.ServiceFactory` |
| Диалоги JavaFX (Ui: сообщения, подтверждения) | `org.example.fx.util` |
| Service (бизнес-правила, валидация, статистика) | `org.example.service` |
| Repository / DAO (SQL) | `org.example.repository` |
| Model | `org.example.model` |
| Утилиты (подключение к БД, экспорт) | `org.example.util` |
| SQL-скрипт схемы и тестовых данных | `src/main/java/org/example/sql/database.sql` |

## Порядок запуска

Нужны: Docker, Java 21+, Maven 3.9+.

1. **База данных** (Docker обязателен):

   ```bash
   docker compose up -d --wait
   ```

   При первом запуске на пустом volume таблицы и тестовые данные создаются
   автоматически из `database.sql`. Проверка: `docker compose ps` — статус
   у `postgres` должен быть `healthy`.

2. **JavaFX-приложение (КР2):**

   ```bash
   mvn javafx:run
   ```

3. **Консольное приложение (КР1):**

   ```bash
   mvn exec:java
   # или запустить org.example.Main из IDE
   ```

Остановка базы: `docker compose down` (данные сохраняются в volume;
не добавляйте `-v`, если данные нужны).

## Подключение к базе

Параметры контейнера PostgreSQL заданы напрямую в `docker-compose.yml`
(пользователь `postgres`, пароль `postgres`, база `trainingcentre`, порт 5432).

JavaFX-приложение стучится на `jdbc:postgresql://localhost:5432/trainingcentre` —
эта строка лежит в `src/main/resources/database.properties`
(`db.url`, `db.user`, `db.password`) и должна совпадать с настройками compose.

## Возможности JavaFX-приложения (КР2)

- вкладка «Заявки»: таблица (TableView + ObservableList), добавление/изменение/
  просмотр/удаление с подтверждением, поиск (слушатель, курс, комментарий),
  фильтры (статус, форма обучения, период дат), сортировка (6 вариантов +
  клик по заголовкам столбцов), экспорт текущего набора в .xlsx;
- вкладка «Слушатели»: CRUD связанной сущности, поиск, просмотр заявок
  выбранного слушателя;
- вкладка «Статистика»: 12 показателей (всего, по статусам, по формам обучения,
  доля одобренных, заявки за 30 дней, самый популярный курс, среднее число
  заявок на слушателя);
- валидация ввода в формах, понятные сообщения об ошибках, статус подключения
  к базе в нижней панели главного окна.

## КР3 — backend REST API (каталог `backend/`)

### Предметная модель (перенос Student Hub на тему «Учебный центр»)

| Student Hub (пример) | Учебный центр (КР3) |
|---|---|
| Student | `TrainingApplication` — заявка на обучение |
| StudyGroup | `Course` — справочник учебных программ (+ форма обучения из КР1) |
| StudentStatus | `ApplicationStatus`: NEW / UNDER_REVIEW / APPROVED / REJECTED / CANCELLED |
| RiskLevel | `PriorityLevel` — вычисляемый приоритет обработки заявки |
| StudentNote | `ApplicationNote` — заметка менеджера |
| student_tag | `application_tag` — теги заявки |
| Роли VIEWER / TEACHER / ADMIN | VIEWER (просмотр) / MANAGER (редактирование) / ADMIN |

Вычисляемый показатель — приоритет обработки заявки (`PriorityCalculator`):

- APPROVED / REJECTED / CANCELLED → `NOT_APPLICABLE` (заявка завершена);
- платная заявка ≥ 120 часов → `CRITICAL`;
- платная или программа ≥ 120 часов → `HIGH`;
- программа ≥ 40 часов → `MEDIUM`;
- иначе → `LOW`.

### Структура backend

| Пакет | Назначение |
|---|---|
| `controller` | REST-контроллеры |
| `service` | Бизнес-логика и транзакции |
| `repository` | Spring Data JPA |
| `domain` | JPA-сущности и enum |
| `dto` | Входные/выходные модели REST API |
| `security` | JWT, роли, текущий пользователь, пароли |
| `filter` | Умный поиск и безопасная фильтрация (Specification API) |
| `error` | Единая обработка ошибок |
| `config` | Spring Security, OpenAPI, параметры приложения |
| `db/migration` | SQL-миграции Flyway |

### Запуск

Нужны: Docker, JDK 21+, Maven 3.9+. Из корня проекта:

```bash
# 1. .env уже создан (скопирован с .env.example и заполнен секретами)
./backend/start-compose.sh          # macOS/Linux
# Windows: powershell -ExecutionPolicy Bypass -File .\backend\start-compose.ps1
# Прямой вариант:
docker compose --env-file .env -f backend/docker-compose.yml up -d --wait
```

| Адрес | Назначение |
|---|---|
| http://localhost:8080/ | Web-интерфейс |
| http://localhost:8080/swagger-ui.html | Swagger UI (только администратор) |
| http://localhost:8080/api | REST API (для КР4/Android) |
| http://localhost:8080/actuator/health | Health |
| jdbc:postgresql://localhost:55433/training_centre | PostgreSQL |

Логин администратора и пароли задаются в корневом `.env`
(`BOOTSTRAP_ADMIN_EMAIL` / `BOOTSTRAP_ADMIN_PASSWORD`); после первого входа
система требует заменить временный пароль.

Тесты: `cd backend && mvn test` (smoke-тест контекста, бизнес-правило
приоритета, умный фильтр, политика паролей — на H2).

