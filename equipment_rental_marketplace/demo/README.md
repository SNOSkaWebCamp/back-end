# Демонстрационный каталог

Набор содержит 50 объявлений о прокате оборудования. Имена владельцев и объявления вымышлены. У каждой категории есть своя обложка, общая для объявлений этой категории.

Чтобы загрузить набор в работающий Docker-стек, выполни из корня проекта в PowerShell:

```powershell
$demo = './back-end/equipment_rental_marketplace/demo'
docker compose cp "$demo/photos/." backend:/app/uploads/equipment/
$OutputEncoding = [System.Text.UTF8Encoding]::new($false)
Get-Content -Raw -Encoding utf8 "$demo/catalog.sql" |
    docker compose exec -T db psql -v ON_ERROR_STOP=1 -U app_user -d equipment_rental
```

Набор можно загружать повторно. Объявления определяются по фиксированным UUID, владельцы — по адресам в зарезервированном домене `.invalid`. Обложки и строки базы данных сохраняются в томах Compose.

Обложки сгенерированы встроенным ImageGen. Для каждой категории использован промпт предметной съёмки соответствующего оборудования в формате 3:2, на светлом студийном фоне с мягким дневным светом, без людей, надписей и логотипов.
