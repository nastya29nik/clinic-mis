# Clinic MIS

REST API частной клиники для записи на приём, ведения медкарт, выставления счетов и отчётности.

## Запуск

Нужны JDK 21 и Docker с Compose. Из корня проекта выполните в PowerShell:

```powershell
docker compose up -d --wait clinic-db
.\mvnw.cmd spring-boot:run
```

Compose запускает PostgreSQL на порту `5432`. Если порт занят, измените внешний порт в `docker-compose.yml` и укажите тот же `DB_PORT` в `.env`. При запуске приложения Flyway создаст таблицы и загрузит тестовые данные. 
## Демонстрация
Откройте [Swagger UI](https://app.swaggerhub.com/apis/guzovaviktoriaorgani/clinic-mis/1.0.0#/).