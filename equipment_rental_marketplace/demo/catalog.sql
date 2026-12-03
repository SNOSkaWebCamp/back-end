-- Вымышленные демонстрационные объявления. Повторный запуск безопасен.
-- Только локальные демонстрационные данные.
BEGIN;

CREATE TEMP TABLE catalog_demo_accounts ON COMMIT DROP AS
SELECT * FROM (VALUES
    ('Алексей Ветров', 'owner@test.ru', 'catalog-owner-01@equipment-demo.invalid', '$2a$10$1L1b3RdGcNami8j3OwvXGe0hznV7WpcuEf8Wqoc2ZKf2OcUCSvBhe', 'owner'::users_role),
    ('Демо-арендатор', 'rental@test.ru', 'renter@equipment-demo.invalid', '$2a$10$1trKZ67Jt5riWcuvwzlSY.Xz2Lf.JJC5Uja4Se.hkK/O0p3DV5pgi', 'renter'::users_role)
) AS account(name, email, legacy_email, password_hash, role);

UPDATE users u
SET email = account.email, password_hash = account.password_hash, is_email_verified = true
FROM catalog_demo_accounts account
WHERE u.email = account.legacy_email AND u.role = account.role
    AND (u.password_hash = account.password_hash
        OR (u.role = 'owner' AND u.password_hash = '!demo-login-disabled!'));

INSERT INTO users (name, email, password_hash, role, is_email_verified)
SELECT name, email, password_hash, role, true FROM catalog_demo_accounts
ON CONFLICT DO NOTHING;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM catalog_demo_accounts account
        JOIN users u ON u.email = account.email
        WHERE u.role <> account.role OR u.password_hash <> account.password_hash OR NOT u.is_email_verified
    ) THEN
        RAISE EXCEPTION 'Демонстрационные адреса owner@test.ru и rental@test.ru должны быть свободны';
    END IF;
END
$$;

INSERT INTO users (name, email, password_hash, role, is_email_verified) VALUES
    ('Мария Светлова', 'catalog-owner-02@equipment-demo.invalid', '!demo-login-disabled!', 'owner', false),
    ('Илья Озеров', 'catalog-owner-03@equipment-demo.invalid', '!demo-login-disabled!', 'owner', false),
    ('Анна Лескова', 'catalog-owner-04@equipment-demo.invalid', '!demo-login-disabled!', 'owner', false),
    ('Дмитрий Полянин', 'catalog-owner-05@equipment-demo.invalid', '!demo-login-disabled!', 'owner', false),
    ('Ольга Миронова', 'catalog-owner-06@equipment-demo.invalid', '!demo-login-disabled!', 'owner', false),
    ('Павел Речной', 'catalog-owner-07@equipment-demo.invalid', '!demo-login-disabled!', 'owner', false),
    ('Елена Соснова', 'catalog-owner-08@equipment-demo.invalid', '!demo-login-disabled!', 'owner', false),
    ('Сергей Луговой', 'catalog-owner-09@equipment-demo.invalid', '!demo-login-disabled!', 'owner', false),
    ('Наталья Зорина', 'catalog-owner-10@equipment-demo.invalid', '!demo-login-disabled!', 'owner', false)
ON CONFLICT DO NOTHING;

INSERT INTO users (name, email, password_hash, role, is_email_verified) VALUES
    ('Виктор Романов', 'catalog-reviewer-01@equipment-demo.invalid', '!demo-login-disabled!', 'renter', false),
    ('Софья Миронова', 'catalog-reviewer-02@equipment-demo.invalid', '!demo-login-disabled!', 'renter', false)
ON CONFLICT DO NOTHING;

INSERT INTO equipment (id, user_id, title, description, price_per_day, category, image_url, status, created_at)
SELECT v.id::uuid, u.id, v.title, v.description, v.price, v.category, v.image_url, 'ACTIVE', TIMESTAMPTZ '2026-01-15 10:00:00+00'
FROM (VALUES
    ('a72a3a10-4d60-4c28-a7f0-000000000001', 'owner@test.ru', 'Комплект LED PAR 54×3 Вт', 'Четыре прибора с DMX, стойки и кабели в одном кофре. Подойдут для подсветки небольшой сцены.', 1200, 'LIGHTING', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10001.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000002', 'catalog-owner-02@equipment-demo.invalid', 'Световая голова Beam 230', 'Узкий световой луч и смена цвета через DMX. В комплекте струбцина и страховочный трос.', 2500, 'LIGHTING', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10001.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000003', 'catalog-owner-03@equipment-demo.invalid', 'Кольцевая лампа 45 см', 'Регулировка яркости и температуры света, высокая стойка и держатель телефона.', 600, 'LIGHTING', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10001.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000004', 'catalog-owner-04@equipment-demo.invalid', 'Светодиодная трубка RGB', 'Двухфутовая трубка с аккумулятором. В комплекте магнитные держатели и зарядное устройство.', 800, 'LIGHTING', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10001.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000005', 'catalog-owner-05@equipment-demo.invalid', 'Стробоскоп для сцены', 'Компактный стробоскоп с ручной регулировкой частоты. Монтируется на стойку или ферму.', 900, 'LIGHTING', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10001.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000006', 'catalog-owner-06@equipment-demo.invalid', 'Световая стойка с четырьмя приборами', 'Готовый комплект для танцпола: четыре прибора, пульт и стойка. Подключается к обычной розетке.', 1800, 'LIGHTING', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10001.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000007', 'catalog-owner-07@equipment-demo.invalid', 'Неоновая вывеска «Праздник»', 'Тёплый белый свет, прозрачное основание. Можно подвесить или поставить на подставку.', 1500, 'LIGHTING', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10001.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000008', 'catalog-owner-08@equipment-demo.invalid', 'Активная колонка 1000 Вт', 'Колонка для ведущего или фоновой музыки. В комплекте стойка и кабель питания.', 1800, 'SOUND', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10002.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000009', 'catalog-owner-09@equipment-demo.invalid', 'Радиомикрофон с приёмником', 'Ручной микрофон, приёмник и кабель к микшеру. Удобен для ведущего или вопросов из зала.', 900, 'SOUND', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10002.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000010', 'catalog-owner-10@equipment-demo.invalid', 'Микшерный пульт на 12 каналов', 'Подключение микрофонов и ноутбука, встроенные эффекты. Кабели питания и USB прилагаются.', 1400, 'SOUND', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10002.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000011', 'owner@test.ru', 'Сабвуфер 18 дюймов', 'Активный сабвуфер для танцевальной программы. Есть линейный выход для подключения колонок.', 2200, 'SOUND', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10002.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000012', 'catalog-owner-02@equipment-demo.invalid', 'Комплект звука для небольшой свадьбы', 'Две колонки, сабвуфер, микшер и стойки. Кабели подписаны, комплект можно забрать в чехлах.', 5500, 'SOUND', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10002.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000013', 'catalog-owner-03@equipment-demo.invalid', 'Петличная радиосистема', 'Компактный передатчик, приёмник и петличка. Подойдёт для интервью и записи выступлений.', 1000, 'SOUND', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10002.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000014', 'catalog-owner-04@equipment-demo.invalid', 'Портативная колонка с аккумулятором', 'Колонка для выездной церемонии. Работает от аккумулятора, принимает звук по Bluetooth.', 1200, 'SOUND', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10002.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000015', 'catalog-owner-05@equipment-demo.invalid', 'Беззеркальная камера с объективом', 'Камера с универсальным зумом, двумя аккумуляторами и зарядкой. Карта памяти включена.', 3000, 'PHOTO_VIDEO', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10003.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000016', 'catalog-owner-06@equipment-demo.invalid', 'Квадрокоптер с камерой 4K', 'Подойдёт для общих планов площадки. В комплекте пульт, запасные аккумуляторы и кейс.', 4500, 'PHOTO_VIDEO', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10003.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000017', 'catalog-owner-07@equipment-demo.invalid', 'Стабилизатор для камеры', 'Трёхосевой стабилизатор с площадкой и мини-штативом. Подходит для лёгких беззеркальных камер.', 1600, 'PHOTO_VIDEO', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10003.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000018', 'catalog-owner-08@equipment-demo.invalid', 'Штатив с видеоголовой', 'Плавная видеоголова и быстросъёмная площадка. Удобно снимать выступления со сцены.', 700, 'PHOTO_VIDEO', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10003.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000019', 'catalog-owner-09@equipment-demo.invalid', 'Набор постоянного света для съёмки', 'Два источника света, софтбоксы и стойки. Удобно для интервью и предметной съёмки.', 2000, 'PHOTO_VIDEO', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10003.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000020', 'catalog-owner-10@equipment-demo.invalid', 'Экшн-камера с креплениями', 'Крепления для шлема и штатива, запасной аккумулятор и защитный кейс.', 1100, 'PHOTO_VIDEO', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10003.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000021', 'owner@test.ru', 'Генератор пены для вечеринки', 'Для уличных детских праздников. Машина выдаётся со стойкой и ёмкостью для раствора.', 3500, 'SPECIAL_EFFECTS', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10004.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000022', 'catalog-owner-02@equipment-demo.invalid', 'Дым-машина 1500 Вт', 'Быстро заполняет дымом небольшую площадку. В комплекте проводной пульт и стартовый объём жидкости.', 1200, 'SPECIAL_EFFECTS', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10004.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000023', 'catalog-owner-03@equipment-demo.invalid', 'Генератор мыльных пузырей', 'Небольшой автомат для фотозоны или детского праздника. В комплекте пульт и жидкость для пробы.', 900, 'SPECIAL_EFFECTS', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10004.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000024', 'catalog-owner-04@equipment-demo.invalid', 'Снег-машина для праздника', 'Создаёт лёгкие искусственные хлопья. Можно подвесить над площадкой или поставить на стойку.', 2200, 'SPECIAL_EFFECTS', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10004.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000025', 'catalog-owner-05@equipment-demo.invalid', 'Генератор тяжёлого дыма', 'Низкий дым для первого танца или выхода на сцену. В комплекте шланг для направления потока.', 4000, 'SPECIAL_EFFECTS', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10004.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000026', 'catalog-owner-06@equipment-demo.invalid', 'Конфетти-пушка с пультом', 'Электрическая пушка для бумажного конфетти. Подойдёт для финала выступления в большом зале.', 1800, 'SPECIAL_EFFECTS', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10004.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000027', 'catalog-owner-07@equipment-demo.invalid', 'Бензогенератор 3 кВт', 'Источник питания для уличного света и небольшой аппаратуры. Перед выдачей проверяю запуск.', 2200, 'POWER', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10005.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000028', 'catalog-owner-08@equipment-demo.invalid', 'Инверторный генератор 2 кВт', 'Тихий генератор для выездной съёмки и небольшой площадки. Удобно перевозить в багажнике.', 2500, 'POWER', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10005.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000029', 'catalog-owner-09@equipment-demo.invalid', 'Бензогенератор 6 кВт', 'Модель для площадки с несколькими потребителями. Выдаётся с колёсами и ручкой для перемещения.', 3800, 'POWER', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10005.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000030', 'catalog-owner-10@equipment-demo.invalid', 'Кабельная катушка 50 м', 'Удлинитель на катушке с защитными крышками, удобен для выездной сцены и шатра.', 500, 'POWER', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10005.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000031', 'owner@test.ru', 'Распределительный щит 32 А', 'Для распределения питания между светом и звуком. Выходы подписаны, корпус закрывается.', 1000, 'POWER', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10005.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000032', 'catalog-owner-02@equipment-demo.invalid', 'Портативная электростанция 1 кВт·ч', 'Аккумуляторный источник для ноутбуков, камер и света. Есть розетки и USB, выдаётся заряженным.', 2000, 'POWER', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10005.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000033', 'catalog-owner-03@equipment-demo.invalid', 'Проектор Full HD 4000 люмен', 'Яркий проектор для презентации или вечернего кинопоказа. HDMI и пульт в кейсе.', 2600, 'STAGE_PROJECTION', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10006.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000034', 'catalog-owner-04@equipment-demo.invalid', 'Экран на треноге 180×180 см', 'Матовое полотно для небольшого зала. Тренога складывается, в комплекте чехол.', 800, 'STAGE_PROJECTION', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10006.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000035', 'catalog-owner-05@equipment-demo.invalid', 'Сценический подиум 2×1 м', 'Один модуль с регулируемыми ножками. Подходит для выступлений, награждений и фотосъёмки.', 1500, 'STAGE_PROJECTION', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10006.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000036', 'catalog-owner-06@equipment-demo.invalid', 'Телесуфлёр для выступлений', 'Экран и стекло для ведущего или записи на камеру. В комплекте держатель и защитный кофр.', 1800, 'STAGE_PROJECTION', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10006.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000037', 'catalog-owner-07@equipment-demo.invalid', 'Телевизор 55 дюймов со стойкой', 'Телевизор с мобильной напольной стойкой для фотозоны, презентации или выставки.', 3000, 'STAGE_PROJECTION', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10006.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000038', 'catalog-owner-08@equipment-demo.invalid', 'Проекционный экран 3×2 м', 'Разборная рама и полотно для большого зала. Все части помещаются в транспортный чехол.', 1600, 'STAGE_PROJECTION', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10006.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000039', 'catalog-owner-09@equipment-demo.invalid', 'Складной банкетный стол', 'Стол на шесть человек. Ножки складываются, столешницу удобно переносить за ручку.', 500, 'EVENT_FURNITURE', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10007.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000040', 'catalog-owner-10@equipment-demo.invalid', 'Комплект из десяти складных стульев', 'Десять одинаковых стульев для церемонии или мастер-класса. Складываются для перевозки.', 1200, 'EVENT_FURNITURE', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10007.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000041', 'owner@test.ru', 'Барная стойка для выездного мероприятия', 'Разборная стойка с рабочей полкой для бармена. Подходит для напитков или кофе-брейка.', 2500, 'EVENT_FURNITURE', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10007.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000042', 'catalog-owner-02@equipment-demo.invalid', 'Шатёр 3×3 м с боковыми стенками', 'Складной каркас и съёмные боковины. В комплекте сумка, растяжки и колышки.', 2800, 'EVENT_FURNITURE', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10007.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000043', 'catalog-owner-03@equipment-demo.invalid', 'Стойка регистрации гостей', 'Компактная стойка с полкой для списков и бейджей. Подходит для выставки или конференции.', 1400, 'EVENT_FURNITURE', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10007.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000044', 'catalog-owner-04@equipment-demo.invalid', 'Комплект мягких пуфов', 'Четыре мягких пуфа для зоны отдыха. Чехлы снимаются, оттенки спокойные и нейтральные.', 1800, 'EVENT_FURNITURE', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10007.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000045', 'catalog-owner-05@equipment-demo.invalid', 'Комплект из четырёх раций', 'Четыре рации, гарнитуры и зарядные базы. Подойдут для координаторов на большой площадке.', 1200, 'OTHER', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10008.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000046', 'catalog-owner-06@equipment-demo.invalid', 'Термопот на 10 литров', 'Удобен для чайной зоны. Держит температуру, оснащён кнопкой подачи воды.', 600, 'OTHER', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10008.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000047', 'catalog-owner-07@equipment-demo.invalid', 'Аппарат для попкорна', 'Аппарат для фуршета или кинопоказа. Выдаётся с мерной ложкой и совком для подачи.', 1800, 'OTHER', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10008.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000048', 'catalog-owner-08@equipment-demo.invalid', 'Аппарат для сахарной ваты', 'Настольный аппарат для праздничной зоны. В комплекте защитный купол и мерная ложка.', 1600, 'OTHER', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10008.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000049', 'catalog-owner-09@equipment-demo.invalid', 'Мобильная гардеробная стойка', 'Разборная стойка на колёсах. Подойдёт для временного гардероба или костюмерной.', 700, 'OTHER', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10008.png'),
    ('a72a3a10-4d60-4c28-a7f0-000000000050', 'catalog-owner-10@equipment-demo.invalid', 'Электрический обогреватель для шатра', 'Тепловентилятор для закрытого шатра. Два режима мощности, есть встроенный термостат.', 1100, 'OTHER', '/uploads/equipment/85d52a04-7dba-4f82-9a7e-7de48da10008.png')
) AS v(id, owner_email, title, description, price, category, image_url)
JOIN users u ON u.email = v.owner_email AND u.role = 'owner'
ORDER BY md5(v.id)
ON CONFLICT (id) DO NOTHING;

-- Фиксированные даты и UUID позволяют повторно загрузить данные и сохранить оценки пользователей.
CREATE TEMP TABLE catalog_demo_items ON COMMIT DROP AS
SELECT ('a72a3a10-4d60-4c28-a7f0-' || lpad(item_no::text, 12, '0'))::uuid AS id, item_no
FROM generate_series(1, 50) AS items(item_no);

UPDATE equipment e
SET created_at = e.created_at + (item.item_no - 1) * interval '1 day'
FROM catalog_demo_items item
WHERE e.id = item.id AND e.created_at = TIMESTAMPTZ '2026-01-15 10:00:00+00';

CREATE TEMP TABLE catalog_demo_rentals ON COMMIT DROP AS
SELECT md5(e.id::text || ':' || coalesce(account.legacy_email, u.email))::uuid AS order_id, e.id AS equipment_id,
       u.id AS renter_id, e.price_per_day,
       DATE '2026-03-10' + 3 * item.item_no + renter.position AS rental_date,
       CASE WHEN item.item_no = 1 AND renter.position = 2 THEN NULL
            ELSE 3 + (item.item_no * (renter.position + 1) + renter.position) % 3 END AS score
FROM catalog_demo_items item
JOIN equipment e ON e.id = item.id
CROSS JOIN (VALUES
    ('catalog-reviewer-01@equipment-demo.invalid', 0),
    ('catalog-reviewer-02@equipment-demo.invalid', 1),
    ('rental@test.ru', 2)
) AS renter(email, position)
JOIN users u ON u.email = renter.email AND u.role = 'renter'
LEFT JOIN catalog_demo_accounts account ON account.email = u.email
WHERE renter.position < 2 OR item.item_no IN (1, 11, 21);

INSERT INTO orders (id, equipment_id, renter_id, start_date, end_date, total_price, status, created_at, updated_at)
SELECT order_id, equipment_id, renter_id, rental_date, rental_date + 1,
       price_per_day, 'COMPLETED', rental_date - 1, rental_date + 1
FROM catalog_demo_rentals
ON CONFLICT (id) DO NOTHING;

INSERT INTO equipment_ratings (equipment_id, renter_id, score)
SELECT equipment_id, renter_id, score FROM catalog_demo_rentals WHERE score IS NOT NULL
ON CONFLICT (equipment_id, renter_id) DO NOTHING;

COMMIT;
