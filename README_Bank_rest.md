# Система управления банковскими картами

Backend-приложение на Java (Spring Boot) для управления банковскими картами.

## Технологии

- Java 17
- Spring Boot 3.2.5
- Spring Security + JWT
- Spring Data JPA
- PostgreSQL
- Liquibase
- Docker / Docker Compose
- Swagger / OpenAPI 3.0

## Требования

- Docker Desktop
- Java 17+
- Maven 3.9+

## Запуск

### 1. Клонировать репозиторий

```bash
git clone https://github.com/Web-Programmer-B-P/bank-cards-api.git
cd bank-cards-api
```

### 2. Создать `.env` файл в корне проекта

```env
DB_URL=jdbc:postgresql://localhost:5432/bankcards
DB_USERNAME=postgres
DB_PASSWORD=postgres
JWT_SECRET=404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970
JWT_EXPIRATION=86400000
ENCRYPTION_KEY=1234567890123456
```

### 3. Запустить через Docker Compose

```bash
docker-compose up --build
```

Приложение: `http://localhost:8080`  
Swagger UI: `http://localhost:8080/swagger-ui.html`

### 4. Запуск локально (без Docker)

```bash
# Запустить только БД
docker-compose up postgres -d

# Запустить приложение
mvn spring-boot:run
```

## Роли

| Роль | Возможности |
|------|------------|
| `ADMIN` | Создаёт, блокирует, активирует, удаляет карты. Управляет пользователями. Видит все карты |
| `USER` | Просматривает свои карты, запрашивает блокировку, делает переводы между своими картами |

## API

### Аутентификация

| Метод | URL | Описание | Доступ |
|-------|-----|----------|--------|
| POST | `/api/auth/register` | Регистрация | Все |
| POST | `/api/auth/login` | Вход, получение JWT | Все |

### Карты — ADMIN

| Метод | URL | Описание |
|-------|-----|----------|
| POST | `/api/cards/admin/users/{userId}` | Создать карту для пользователя |
| GET | `/api/cards/admin` | Получить все карты |
| PATCH | `/api/cards/admin/{cardId}/block` | Заблокировать карту |
| PATCH | `/api/cards/admin/{cardId}/activate` | Активировать карту |
| DELETE | `/api/cards/admin/{cardId}` | Удалить карту |

### Карты — USER

| Метод | URL | Описание |
|-------|-----|----------|
| GET | `/api/cards/my` | Мои карты (фильтр по статусу + пагинация) |
| PATCH | `/api/cards/my/{cardId}/block` | Запросить блокировку карты |
| POST | `/api/cards/my/transfer` | Перевод между своими картами |

### Пользователи — ADMIN

| Метод | URL | Описание |
|-------|-----|----------|
| GET | `/api/users` | Все пользователи |
| GET | `/api/users/{id}` | Пользователь по id |
| DELETE | `/api/users/{id}` | Удалить пользователя |

## Безопасность

- Номера карт хранятся в зашифрованном виде (AES-128)
- Отображаются только маской: `**** **** **** 1234`
- JWT токен передаётся в заголовке: `Authorization: Bearer <token>`
- Секреты вынесены в `.env` файл, не коммитятся в git

## Атрибуты карты

| Поле | Описание |
|------|----------|
| Номер карты | Хранится зашифрованным, отображается маской |
| Владелец | Имя держателя карты |
| Срок действия | Дата истечения |
| Статус | `ACTIVE`, `BLOCKED`, `EXPIRED` |
| Баланс | Текущий баланс |

## Тестирование

```bash
mvn test
```

Покрытие: сервисный слой (AuthService, CardService) и контроллеры (AuthController, CardController).

## База данных

Миграции выполняются автоматически через Liquibase при старте приложения.

Дефолтный администратор:
- username: `admin`
- password: `admin123`

## Документация

OpenAPI спецификация: `docs/openapi.yaml`  
Swagger UI: `http://localhost:8080/swagger-ui.html`