# MentorFlow

Платформа для организации IT-менторства. Помогает находить менторов и менти через доску объявлений, планировать консультации и выстраивать процесс обучения с помощью дорожных карт с интеграцией коммитов из GitHub.

Проект переработан в соответствии с **методологией 12 факторов** (Cloud Native) для курса SRE:
* Приложение работает как полностью stateless-процесс.
* Конфигурация вынесена в переменные окружения.
* Настроены healthchecks для всех компонентов инфраструктуры.
* Реализован graceful shutdown.

## 🛠 Стек технологий

* **Backend:** Java 21, Spring Boot 3.5.14
* **База данных:** PostgreSQL 16 (миграции через Flyway)
* **Кэш:** Redis 7
* **Frontend:** Freemarker (SSR)
* **Инфраструктура:** Docker, Docker Compose, Kubernetes (Minikube)

## 🚀 Как запустить локально (через Docker Compose)

Для запуска приложения на вашей машине потребуются установленные **Docker** и **Docker Compose**.

### 1. Подготовка конфигурации

В корне проекта создайте файл `.env` на основе предоставленного шаблона `.env_dist`.

В Linux/macOS это можно сделать командой:
```bash
cp .env_dist .env
```

Обязательно откройте файл `.env` и подставьте ваш действующий токен GitHub в переменную `GITHUB_TOKEN`, иначе функционал синхронизации шагов дорожной карты не будет работать:

```env
# Настройки PostgreSQL
POSTGRES_USER=postgres
POSTGRES_PASSWORD=postgres
POSTGRES_DB=mentorflow_db
POSTGRES_URL=jdbc:postgresql://db:5432/mentorflow_db

# Токен для интеграции с GitHub API
GITHUB_TOKEN=ваш_реальный_токен_здесь

# Настройки Redis
REDIS_HOST=redis
REDIS_PORT=6379
```

### 2. Запуск инфраструктуры

Выполните сборку и запуск всех контейнеров в фоновом режиме:

```bash
docker-compose up -d --build
```

Дождитесь, пока все контейнеры перейдут в статус `healthy` (база данных применит миграции Flyway, а приложение успешно стартует)

### 3. Доступ к сервисам

После успешного запуска сервисы будут доступны по следующим адресам:

* **Веб-интерфейс приложения:** [http://localhost:8080](http://localhost:8080)
* **Проверка состояния (Healthcheck):** [http://localhost:8080/actuator/health](http://localhost:8080/actuator/health)
* **База данных PostgreSQL:** `localhost:5433`
* **Кэш и сессии Redis:** `localhost:6379`

### Остановка приложения в Docker

Чтобы корректно остановить приложение и удалить контейнеры (данные в БД сохранятся благодаря volume), выполните:

```bash
docker-compose down
```

## ☸️ Как запустить в Kubernetes (Minikube)

Проект полностью готов к развертыванию в кластере Kubernetes. Манифесты настроены с учетом сохранения состояния базы данных (StatefulSet + PersistentVolumeClaim)

1. Укажите ваш токен GitHub в файле `k8s/app/config.yml`.
2. Примените все манифесты одной командой:

```bash
kubectl apply -k k8s/
```

3. Дождитесь перехода всех подов в статус `Running` (проверить можно командой `kubectl get pods -w`).
4. Для доступа к веб-интерфейсу пробросьте порт наружу с помощью встроенной утилиты Minikube:

```bash
minikube service mentorflow-service -n mentorflow
```

Для удаления всех ресурсов кластера выполните: `kubectl delete -k k8s/`

## 🧩 Добавление нового функционала

Проект построен по классическому слоистому паттерну Spring Boot. Чтобы добавить новую логику:

1. **API**: Опишите эндпоинты в `openapi.yaml` или создайте контроллер в пакете `controller`.
2. **Бизнес-логика**: Реализуйте интерфейс и класс сервиса в пакете `service`.
3. **БД**: Добавьте сущность в `entity` и интерфейс в `repository`, а также напишите новую миграцию в `db/migration`.

### Локальный профиль (In-memory сессии)

При необходимости хранение HTTP-сессий можно переключить из Redis в локальную память (in-memory). Для этого достаточно активировать профиль `local`, добавив настройку в файл `.env`:

```env
SPRING_PROFILES_ACTIVE=local
```

## Генерация нагрузки и проверка дашбордов

Для проверки метрик приложения и базы данных в Grafana предусмотрены два скрипта:

1. **HTTP-нагрузка на приложение (`load_generator.py`)** — генерирует поток `GET`-запросов (~60 RPS) к `/login` и `/api/v1/users`:
```bash
kubectl port-forward svc/mentorflow-service 8080:8080 -n mentorflow
python load_generator.py
```

2. **Транзакционная нагрузка на PostgreSQL (db_load_generator.ps1)** — каждые 10 секунд выполняет пакетные операции INSERT, UPDATE и DELETE в БД mentorflow_db внутри пода postgres-statefulset-0 для отображения метрик записи в дашборде PostgreSQL Exporter:
```bash
.\db_load_generator.ps1
```