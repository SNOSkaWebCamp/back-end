# Бери на праздник

Маркетплейс аренды оборудования для мероприятий и коротких проектов. Владельцы размещают технику, арендаторы находят подходящие предложения и отправляют заявки на нужные даты.

## Что реализовано

- Регистрация и вход пользователей, подтверждение адреса электронной почты, получение текущего профиля.
- Каталог оборудования с поиском, фильтрами по категории, дневной цене и доступности на даты; сортировка по дате публикации и цене.
- Страницы оборудования с фотографиями и календарём доступности. Владелец может создавать, редактировать и удалять собственные предложения.
- Создание заявок на аренду, просмотр своих заказов и смена статуса заказа.
- Рейтинги оборудования.
- React-интерфейс и Spring Boot API с PostgreSQL.

## Локальный запуск

Нужны Docker Desktop или Docker Engine с Docker Compose 2.20.3 или новее. Выполняйте команды из корня проекта, где находится `compose.yaml`.

Если корневого `.env` ещё нет, создайте его и подставьте свои значения:

```dotenv
POSTGRES_PASSWORD=your-local-database-password
JWT_SECRET=
SMTP_HOST=
SMTP_PORT=587
SMTP_USERNAME=
SMTP_PASSWORD=
SMTP_FROM=
FRONTEND_ORIGIN=http://localhost:5173
```

Для `JWT_SECRET` нужны минимум 32 случайных байта в Base64. Сгенерируйте значение в PowerShell и вставьте вывод в `.env`:

```powershell
$jwtKey = [byte[]]::new(32)
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($jwtKey)
[Convert]::ToBase64String($jwtKey)
```

Для регистрации настройте SMTP с аутентификацией и STARTTLS. Приложение отправляет на почту код подтверждения. Храните реальные пароли и ключи только в локальном `.env`.

```powershell
Set-Location C:\webcamp
docker compose up --build -d
docker compose ps
```

Откройте [интерфейс](http://localhost:5173) и проверьте [API каталога через Nginx](http://localhost:5173/api/equipment). Для локальной отладки Spring Boot доступен на `localhost:18080`, PostgreSQL — на `localhost:5432`. Если приложение ещё запускается или возникла ошибка, посмотрите журналы командой `docker compose logs --tail=100 frontend backend db`.

Compose хранит данные PostgreSQL и загруженные фотографии в именованных томах. Чтобы остановить приложение, сохранив данные:

```powershell
docker compose down
```

