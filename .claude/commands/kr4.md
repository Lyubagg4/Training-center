онтрольная работа №4. Разработка Android-приложения информационной системы

Важно. Android-приложение выполняется по той же теме команды, что и КР №1, КР №2 и КР №3. Функциональные требования для всех тем одинаковы. Проект из каталога android-client используется как пример реализации на чистой Java. Защита проекта (по командам) - пояснение кода и ответы на вопросы.
Архив с готовой системой прикреплен в самом низу страницы Контрольной работы №4. Android-проект находится в каталоге android-client.

Связь с КР №3
Сначала должен быть запущен backend. Android-приложение не подключается к PostgreSQL напрямую. Оно работает через REST API, разработанный в КР №3. PostgreSQL и Spring Boot необходимо запустить через Docker до запуска Android-клиента.

Установка Docker Desktop для Windows
В КР №4 не требуется и не следует переносить JDBC-подключение из JavaFX. Android обращается к backend по HTTP, а backend выполняет работу с PostgreSQL.

Подготовка проекта
Необходимое программное обеспечение
Android Studio.
JDK 17 для Android-проекта. Android Studio может использовать встроенную JDK.
Android SDK.
Android Emulator или физическое Android-устройство.
Docker Desktop для запуска backend и PostgreSQL из КР №3.
Android Studio рекомендуется использовать как основную среду для КР №4. Она импортирует Gradle-проект, загружает зависимости и позволяет создать эмулятор. Если при первом открытии возникают ошибки Gradle, SDK или эмулятора, преподаватель поможет выполнить первоначальную настройку.
Порядок запуска
Сначала запустите backend из КР №3.
Проверьте адрес http://localhost:8080/actuator/health на компьютере.
Откройте в Android Studio каталог android-client.
Дождитесь завершения Gradle Sync.
Запустите Android Emulator.
Проверьте, что debug API настроен на http://10.0.2.2:8080/api/.
Запустите конфигурацию app.
Выполните вход и убедитесь, что данные приходят с backend.
Адрес backend в Android Emulator
В Android Emulator адрес localhost относится к самому эмулятору. Для обращения к компьютеру используется 10.0.2.2. Поэтому готовый проект использует адрес http://10.0.2.2:8080/api/.

Для физического устройства можно использовать adb reverse tcp:8080 tcp:8080 и адрес http://127.0.0.1:8080/api/.

Данные готового примера
Параметр	Значение
REST API для Android Emulator	http://10.0.2.2:8080/api/
Backend на компьютере	http://localhost:8080/
Логин администратора	admin@example.org
Временный пароль администратора	Adm1!750DF9E52689A0B47E4DE85BC5C8AAC0
Технологии проекта из архива
Компонент	Версия или назначение
Язык	Java. Kotlin в этой контрольной работе не требуется.
Android Gradle Plugin	8.13.2
Gradle Wrapper	8.13
compileSdk	37
targetSdk	35
minSdk	26
Java source level	17
AppCompat	1.7.0
AndroidX Activity	1.10.1
RecyclerView	1.4.0
SwipeRefreshLayout	1.1.0
Material Components	1.12.0
Retrofit	2.11.0
Gson Converter	2.11.0
OkHttp	4.12.0
Gson	2.11.0
JUnit	4.13.2
Функциональные требования для всех тем
Android-клиент должен предоставлять пользователю основные функции backend из КР №3. Названия экранов, сущностей и полей меняются в соответствии с темой команды.

1. Экран входа
   Поля логина и пароля.
   Кнопка входа.
   Понятное сообщение при неправильных данных.
   В запросе входа для native-клиента передается тип NATIVE.
   После успешного входа access JWT хранится только в памяти приложения.
   Refresh-токен хранится в зашифрованном виде.
   Если backend требует смену временного пароля, пользователь выполняет ее перед переходом к основной части приложения.
   При наличии refresh-токена приложение пытается восстановить сессию без повторного ввода пароля.
2. Главное меню
   Информация о текущем пользователе.
   Переход к аналитике.
   Переход к основной сущности.
   Переход к справочнику.
   Переход к пользователям для администратора.
   Переход к журналу аудита для администратора.
   Смена пароля.
   Выход.
3. Аналитическая панель
   Общее количество записей.
   Количество активных и архивных.
   Количество записей по логическому признаку своей темы.
   Среднее значение основного числового показателя.
   Группировка по справочнику.
   Группировка по статусу.
   Группировка по вычисляемому показателю.
4. Список основной сущности
   RecyclerView со списком.
   Поиск и умный фильтр.
   Серверная пагинация.
   Обновление через SwipeRefreshLayout.
   Переход в карточку записи.
   Кнопка создания для роли с правом редактирования.
   Выбор нескольких записей для массовой операции.
   Импорт CSV.
   Экспорт CSV.
5. Карточка основной сущности
   Отображение основных полей.
   Отображение статуса, справочной сущности, числового показателя, логического признака, тегов и вычисляемого показателя.
   Редактирование для пользователя с правом изменения.
   Архивирование.
   Восстановление.
   Окончательное удаление только администратором и только для архивной записи.
   Отдельный блок заметок или комментариев.
6. Создание и изменение
   Отдельный экран или диалог формы.
   Проверка обязательных полей на клиенте.
   Получение справочника с backend.
   Выбор статуса.
   Ввод числового показателя.
   Ввод логического признака.
   Ввод тегов.
   При изменении передается актуальное значение version.
7. Справочная сущность
   Просмотр списка.
   Создание для администратора.
   Изменение для администратора.
   Включение и отключение записи.
   Обновление экрана после изменения.
8. Заметки или комментарии
   Загрузка заметок выбранной записи.
   Создание.
   Изменение.
   Удаление.
   Отображение автора и времени.
   Поддержка закрепленной заметки или другого аналогичного признака.
9. Массовые операции
   Выбор нескольких записей.
   Архивирование.
   Восстановление.
   Изменение статуса.
   Добавление тега.
   Удаление тега.
   Отображение количества успешных операций и ошибок.
10. Импорт и экспорт CSV
    Выбор CSV-файла системным file picker.
    Отправка файла как multipart/form-data.
    Сначала выполняется предварительная проверка.
    Пользователь видит количество корректных и ошибочных строк.
    При отсутствии ошибок пользователь подтверждает импорт.
    Экспорт сохраняется в выбранный пользователем файл через системный механизм работы с документами.
11. Пользователи и аудит
    Экраны доступны только администратору.
    Управление пользователями включает создание, изменение ролей, включение и отключение учетной записи и сброс временного пароля.
    Журнал аудита содержит поиск и вывод событий.
    Если роль не позволяет открыть экран, соответствующий пункт интерфейса не показывается.
    Работа с REST API
    В архиве методы backend собраны в Retrofit-интерфейсе StudentHubApi. В своей работе методы и DTO должны называться по предметной области команды.

Retrofit описывает REST-методы.
Gson Converter преобразует JSON.
OkHttp Interceptor добавляет Bearer access JWT к защищенным запросам.
К запросу добавляется correlation ID.
OkHttp Authenticator выполняет refresh после HTTP 401.
Исходный запрос после успешного refresh повторяется один раз.
Параллельные refresh-запросы синхронизируются.
Пароли и токены не выводятся в Logcat.
Сетевые запросы не выполняются в главном UI-потоке.
Безопасное хранение токенов
В проекте из архива access JWT хранится в памяти процесса. Refresh-токен шифруется AES/GCM ключом из Android Keystore, после чего зашифрованное значение сохраняется в SharedPreferences.

Пароль пользователя не сохраняется.
Refresh-токен не хранится открытым текстом.
Access JWT не сохраняется в обычных SharedPreferences.
При выходе локальная сессия очищается.
Если refresh завершился ошибкой, приложение возвращает пользователя на экран входа.
Release-сборка использует HTTPS.
Структура Android-проекта
Каталог или класс	Назначение
model	DTO REST API.
net	Retrofit, OkHttp, interceptor, authenticator и обработка сетевых ошибок.
security	Сессия и зашифрованное хранение refresh-токена.
ui	Activity и экраны.
ui/adapter	RecyclerView Adapter.
util	Валидация, форматирование и работа с файлами.
res/layout	XML-разметка экранов и диалогов.
res/menu	Меню экранов.
res/values	Строки, цвета и тема.
Готовый build.gradle верхнего уровня
plugins {
id 'com.android.application' version '8.13.2' apply false
}
Готовый settings.gradle
pluginManagement {
repositories {
google()
mavenCentral()
gradlePluginPortal()
}
}

plugins {
id 'org.gradle.toolchains.foojay-resolver-convention' version '0.10.0'
}

dependencyResolutionManagement {
repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
repositories {
google()
mavenCentral()
}
}

rootProject.name = "StudentHubAndroid"
include ':app'
Готовый app/build.gradle
Конфигурация ниже повторяет версии и основные настройки Android-проекта из архива. namespace, applicationId и имя проекта необходимо заменить под свою тему.

plugins {
id 'com.android.application'
}

android {
namespace 'ru.mirea.studenthub.android'
compileSdk 37

    defaultConfig {
        applicationId "ru.mirea.studenthub.android"
        minSdk 26
        targetSdk 35
        versionCode 2
        versionName "1.1.0"

        testInstrumentationRunner "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField "String", "API_BASE_URL", '"https://example.invalid/api/"'
    }

    buildTypes {
        debug {
            applicationIdSuffix ".debug"
            versionNameSuffix "-debug"

            def debugApi = project.findProperty('STUDENTHUB_DEBUG_API_URL')
                    ?: 'http://10.0.2.2:8080/api/'

            buildConfigField "String", "API_BASE_URL", "\"${debugApi}\""
        }

        release {
            minifyEnabled true
            shrinkResources true

            def releaseApi = project.findProperty('STUDENTHUB_API_URL')
                    ?: 'https://example.invalid/api/'

            buildConfigField "String", "API_BASE_URL", "\"${releaseApi}\""

            proguardFiles getDefaultProguardFile(
                    'proguard-android-optimize.txt'
            ), 'proguard-rules.pro'
        }
    }

    compileOptions {
        coreLibraryDesugaringEnabled true
        sourceCompatibility JavaVersion.VERSION_17
        targetCompatibility JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig true
    }

    packaging {
        resources.excludes.addAll([
                'META-INF/DEPENDENCIES',
                'META-INF/LICENSE',
                'META-INF/LICENSE.txt',
                'META-INF/NOTICE',
                'META-INF/NOTICE.txt'
        ])
    }
}

dependencies {
coreLibraryDesugaring 'com.android.tools:desugar_jdk_libs:2.1.5'

    implementation 'androidx.appcompat:appcompat:1.7.0'
    implementation 'androidx.activity:activity:1.10.1'
    implementation 'androidx.coordinatorlayout:coordinatorlayout:1.2.0'
    implementation 'androidx.recyclerview:recyclerview:1.4.0'
    implementation 'androidx.swiperefreshlayout:swiperefreshlayout:1.1.0'
    implementation 'com.google.android.material:material:1.12.0'

    implementation 'com.squareup.retrofit2:retrofit:2.11.0'
    implementation 'com.squareup.retrofit2:converter-gson:2.11.0'
    implementation 'com.squareup.okhttp3:okhttp:4.12.0'
    implementation 'com.google.code.gson:gson:2.11.0'

    testImplementation 'junit:junit:4.13.2'
    androidTestImplementation 'androidx.test.ext:junit:1.2.1'
    androidTestImplementation 'androidx.test.espresso:espresso-core:3.6.1'
}
Готовый gradle.properties
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
android.nonTransitiveRClass=true
android.enableJetifier=false
android.overridePathCheck=true
Разрешение INTERNET
Основной AndroidManifest должен содержать разрешение INTERNET. Для release cleartext HTTP остается отключенным.

<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.INTERNET" />

    <application
        android:allowBackup="false"
        android:fullBackupContent="false"
        android:usesCleartextTraffic="false">

        <activity
            android:name=".ui.LoginActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

    </application>
</manifest>
HTTP только для локальной debug-сборки
В архиве для локальной разработки используется отдельный app/src/debug/AndroidManifest.xml:

<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
xmlns:tools="http://schemas.android.com/tools">

    <application
        android:networkSecurityConfig="@xml/network_security_config"
        android:usesCleartextTraffic="true"
        tools:replace="android:networkSecurityConfig,android:usesCleartextTraffic" />

</manifest>
Файл app/src/debug/res/xml/network_security_config.xml:

<?xml version="1.0" encoding="utf-8"?>
<network-security-config>
    <base-config cleartextTrafficPermitted="false" />

    <domain-config cleartextTrafficPermitted="true">
        <domain includeSubdomains="false">10.0.2.2</domain>
        <domain includeSubdomains="false">localhost</domain>
        <domain includeSubdomains="false">127.0.0.1</domain>
    </domain-config>
</network-security-config>
Настройка адреса backend
В debug-сборке адрес backend задается через BuildConfig. Для Android Emulator используется http://10.0.2.2:8080/api/.

def debugApi = project.findProperty('STUDENTHUB_DEBUG_API_URL')
?: 'http://10.0.2.2:8080/api/'
Для release нельзя оставлять локальный HTTP-адрес. В release указывается HTTPS-адрес развернутого backend.

Сборка APK
Из каталога android-client debug APK собирается командой:

.\gradlew.bat assembleDebug
Результат находится в app/build/outputs/apk/debug/.

Тесты
Минимум три unit-теста.
Тест правил пароля.
Тест хотя бы одного formatter или validator своей предметной области.
Тест преобразования статуса, текста или другого значения для UI.
Реальные пароли и JWT в тестовых данных не используются.
Что показать на защите КР №4
Запущенный backend КР №3.
Запуск Android-приложения в эмуляторе.
Вход.
Восстановление сессии после повторного открытия приложения.
Аналитическую панель.
Список основной сущности с поиском.
Переход между страницами.
Создание и изменение.
Архивирование и восстановление.
Заметки или комментарии.
Массовую операцию.
Импорт и экспорт CSV.
Справочник.
Различия интерфейса для разных ролей.
Экран пользователей.
Журнал аудита.
Смену пароля и выход.
Retrofit-интерфейс и безопасное хранение refresh-токена.
Результат КР №4. Должно получиться Android-приложение на Java по теме команды, которое работает с backend КР №3 через REST API и предоставляет тот же основной набор функций, что и серверная система.
Архив с проектом Student Hub находится в /Users/zyranova/Downloads/student-hub-suite-rebuilt-2

