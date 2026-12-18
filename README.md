# Clinic MIS

Медицинская информационная система частной клиники. API охватывает расписание и запись на приём, медкарты, аудит, счета и аналитику.

**Стек** — Java 21, Spring Boot 4, PostgreSQL 17, Flyway, OpenAPI и Testcontainers.

## Запуск через Docker Compose

Нужен Docker с Compose. Из корня проекта выполните в PowerShell:

```powershell
Copy-Item .env.example .env
docker compose up --build -d
```

Compose собирает API и запускает его вместе с PostgreSQL. При первом запуске Flyway применяет миграции и загружает тестовые данные. Готовность сервисов можно проверить командой `docker compose ps`, лог приложения — командой `docker compose logs clinic-api`.

Если порт `5432` занят, измените его проброс в `docker-compose.yml` на `5433:5432`. Для остановки используйте `docker compose down`.

## Демонстрация

Описание API доступно на [SwaggerHub](https://app.swaggerhub.com/apis/guzovaviktoriaorgani/clinic-mis/1.0.0#/). Чтобы выполнить запросы, откройте [локальный Swagger UI](http://localhost:8080/swagger-ui.html), нажмите **Authorize** и войдите под нужной тестовой учётной записью.

| Логин | Тестовый пароль | Роль |
| --- | --- | --- |
| `admin` | `admin123` | Администратор |
| `doctor_ivanov` | `doctor123` | Врач |
| `chief` | `chief123` | Главврач |

1. **Запись на приём (`admin`).** Возьмите `patientId` из `GET /api/v1/patients`. В `GET /api/schedules/available-slots` задайте будущий период и `employeeId=3`. Передайте ID пациента, ID врача и время выбранного слота в `POST /api/appointments`. Ответ `201` содержит ID приёма.
2. **Осмотр и счёт (`doctor_ivanov`).** Вызовите `POST /api/medical-records` с ID приёма, жалобами, объективным статусом, диагнозом и одной услугой из `GET /api/services`. В массиве `services` укажите `serviceId` и `quantity`. Приём перейдёт в `COMPLETED`, а ответ вернёт `invoiceId`.
3. **Оплата (`admin`).** Откройте `GET /api/invoices/{id}/details` по полученному `invoiceId`. Отправьте `POST /api/invoices/{id}/pay` с телом `{"paymentMethod":"CARD"}`. Ответ `204` подтверждает оплату, а повторный запрос вернёт `400`.
4. **Отчёт (`chief`).** Отправьте `POST /api/reports/monthly-revenue/refresh` без тела. После ответа `204` откройте `GET /api/reports/monthly-revenue` и проверьте, что оплата учтена в выручке за соответствующий месяц.

## Тесты

Тесты запускаются отдельно от сборки образа. Нужны JDK 21 и работающий Docker.

```powershell
.\mvnw.cmd test
```

На Linux и macOS используйте `./mvnw test`. Testcontainers создаёт временный PostgreSQL. Тесты проверяют бронирование, откат транзакций, аудит, биллинг и аналитику.