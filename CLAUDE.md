# Car Price Depreciation Visualizer

## Цель проекта
Веб-приложение для анализа амортизации (потери стоимости) автомобилей на основе объявлений с Drom.ru.
Пользователь выбирает одну или несколько моделей и видит, как средняя цена меняется с возрастом автомобиля.
Источник данных по автомобилям https://huggingface.co/datasets/zavzyatiy/cars_from_drom.ru_archive_2007-2025

---

## Стек
- **Java 21** (virtual threads, records)
- **Spring Boot 3.x**
- **Spring Data JPA** (Hibernate)
- **PostgreSQL** — основное хранилище
- **Thymeleaf** — серверный рендеринг HTML
- **Chart.js** (CDN) — интерактивные графики в браузере
- **Apache Commons CSV** — стриминговый парсинг 5.4 GB CSV
- **Maven**

---

## Структура данных

### Исходные файлы (`archive/`)
| Файл | Размер | Назначение |
|------|--------|-----------|
| `drom_archive_2007-2025_full_27-07-2025.csv` | 5.4 GB | Основной датасет объявлений |
| `drom-24-07-2025-all_main_cars_configurations.csv` | 71 MB | Конфигурации авто (не используется в MVP) |
| `city_eng.xlsx` | 162 KB | Города (не используется в MVP) |

### Ключевые колонки основного CSV
| Колонка CSV | Поле в БД | Тип | Примечание |
|-------------|-----------|-----|-----------|
| `Название машины` | `name` | VARCHAR | Полное название: "Toyota Camry" |
| `Год` | `year` | SMALLINT | Год выпуска |
| `Цена` | `price` | BIGINT | Рублей |
| `Метка` | `brand_slug` | VARCHAR | Slug бренда: `toyota`, `bmw` |
| `Пробег` | `mileage` | INT | Км |
| `Тип двигателя` | `engine_type` | VARCHAR | бензин/дизель/электро/гибрид |
| `Коробка передач` | `transmission` | VARCHAR | АКПП/МКПП/вариатор |
| `Тип кузова` | `body_type` | VARCHAR | Может содержать `//` — несколько значений |
| `Регион` | `region` | VARCHAR | |

> **Не хранить:** служебные колонки (`Ошибка_ст`, `Ошибка_знач`, `Пропуски в данных`),
> поля для спецтехники (`Рефрижератор`, `Спальник`, `Моточасы` и т.д.), `Ссылка`, `VIN`, `Номер кузова`.

### Модель извлечения бренда/модели
- `brand_slug` берётся напрямую из колонки `Метка` (например, `aston_martin`)
- Имя бренда для отображения: первое слово(а) из `Название машины` до первого совпадения с моделью
- Модель: всё, что идёт после бренда в `Название машины` (например, "DB9", "Camry", "X5")
- **Стратегия:** при импорте парсить `Название машины` split по пробелу, использовать `Метка` как anchor для определения границы бренда/модели

---

## Архитектура приложения

```
car-price/
├── src/main/java/ru/carPrice/
│   ├── CarPriceApplication.java
│   ├── entity/
│   │   └── CarListing.java          # JPA entity
│   ├── repository/
│   │   └── CarListingRepository.java
│   ├── service/
│   │   ├── ImportService.java       # стриминг CSV → БД
│   │   └── DepreciationService.java # агрегация данных для графика
│   ├── controller/
│   │   ├── ChartController.java     # GET / → страница с графиком
│   │   └── ApiController.java       # GET /api/depreciation → JSON для Chart.js
│   └── dto/
│       ├── DepreciationPoint.java   # {age, avgPrice}
│       └── DepreciationSeries.java  # {modelName, points[]}
└── src/main/resources/
    ├── templates/
    │   └── index.html               # Thymeleaf + Chart.js
    └── application.properties
```

---

## Ключевые решения

### Импорт CSV
- **Стриминговый парсинг** через `Apache Commons CSV` — никогда не грузить весь файл в память
- Батч-вставки по **1000 строк** через `JdbcTemplate.batchUpdate` (не через JPA save — слишком медленно)
- Фильтровать при импорте: пропускать строки где `Цена` = null/0, `Год` = null, `Метка` = null
- Прогресс импорта: логировать каждые 100 000 строк
- Импорт запускается **вручную** через POST `/api/import` (не на старте приложения)

### Запросы для графика
```sql
-- Depreciation по возрасту авто для конкретной модели
SELECT
    (EXTRACT(YEAR FROM NOW()) - year) AS age,
    AVG(price)                         AS avg_price,
    COUNT(*)                           AS count
FROM car_listings
WHERE brand_slug = :brandSlug
  AND model = :model
  AND price > 0
  AND year > 0
GROUP BY age
ORDER BY age;
```

### API эндпоинты
| Метод | Путь | Описание |
|-------|------|----------|
| GET | `/` | Главная страница (Thymeleaf) |
| GET | `/api/brands` | Список брендов `[{slug, displayName}]` |
| GET | `/api/models?brand=toyota` | Модели бренда `["Camry", "Corolla", ...]` |
| GET | `/api/depreciation?brand=toyota&model=Camry&brand=bmw&model=X5` | Данные для графика (несколько серий) |
| POST | `/api/import` | Запуск импорта CSV |
| GET | `/api/import/status` | Статус импорта (прогресс) |

### UI (index.html)
- Два выпадающих списка: Бренд → Модель (второй подгружается динамически через fetch)
- Кнопка "Добавить на график" — добавляет серию, не перезагружая страницу
- Кнопка "Очистить" — сбросить все серии
- Chart.js Line chart: ось X = возраст авто (лет), ось Y = средняя цена (₽)
- Каждая серия = отдельная линия с подписью "Бренд Модель"

---

## PostgreSQL

### DDL
```sql
CREATE TABLE car_listings (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(255) NOT NULL,
    brand_slug  VARCHAR(100) NOT NULL,
    model       VARCHAR(200) NOT NULL,
    year        SMALLINT,
    price       BIGINT,
    mileage     INT,
    engine_type VARCHAR(50),
    transmission VARCHAR(50),
    body_type   VARCHAR(100),
    region      VARCHAR(100)
);

-- Обязательные индексы для быстрых запросов
CREATE INDEX idx_brand_model ON car_listings (brand_slug, model);
CREATE INDEX idx_year        ON car_listings (year);
```

### Конфигурация (`application.properties`)
```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/car_price
spring.datasource.username=postgres
spring.datasource.password=postgres
spring.jpa.hibernate.ddl-auto=update
csv.import.path=archive/drom_archive_2007-2025_full_27-07-2025.csv
csv.import.batch-size=1000
```

---

## Соглашения по коду

- Язык интерфейса: **русский**
- Java records для DTO
- Никаких Lombok — Java 21 достаточно выразителен
- Сервисы не зависят от HTTP-слоя (никакого `HttpServletRequest` в Service)
- Тесты: только для `DepreciationService` (unit), импорт не тестируем
- Комментарии в коде: на английском

---

## Что НЕ входит в MVP
- Авторизация
- Фильтры по региону, типу двигателя, кузову (добавить позже при необходимости)
- Конфигурации авто (второй CSV)
- Мобильная адаптация
