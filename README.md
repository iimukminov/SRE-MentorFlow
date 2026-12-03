# SRE-MentorFlow — Cloud-Native IT Mentorship Platform

Платформа для организации IT-менторства: поиск менторов и менти через доску объявлений, планирование консультаций и
отслеживание прогресса обучения по дорожным картам (Roadmaps) с автоматической синхронизацией коммитов из GitHub
API.

Проект спроектирован по методологии **12-Factor App** и практикам **Site Reliability Engineering (SRE)**:

* Полностью stateless-приложение с вынесенной конфигурацией, health-пробами и Graceful Shutdown.
* Отказоустойчивое кэширование с прозрачным фоллбэком (Graceful Degradation) при падении Redis.
* Полный цикл Observability в Kubernetes: **Grafana**, **VictoriaMetrics**, **VictoriaLogs**, **Vector**, **vmalert**, *
  *Alertmanager** и внешний **SLI/SLO-пробер**.
* Встроенный модуль **Chaos Engineering** для контролируемой инъекции сбоев и валидации SLO под нагрузкой.

---

## 🛠 Стек технологий

* **Backend:** Java 21, Spring Boot 3.5, Spring Security, Spring Data JPA, Gradle
* **База данных и кэш:** PostgreSQL 16 (Flyway), Redis 7 (`CustomCacheErrorHandler`)
* **Frontend:** Apache FreeMarker (SSR)
* **Оркестрация:** Docker, Docker Compose, Kubernetes (Minikube, Kustomize, StatefulSet, Jobs)
* **Observability & SRE:** Grafana, VictoriaMetrics, VictoriaLogs, Vector, vmalert, Alertmanager, `postgres_exporter`,
  Micrometer, Python (`prober.py`, `load_generator.py`)

---

## 🏗 Инженерные и SRE-решения

1. **Graceful Degradation (Redis Fallback):** При недоступности Redis кастомный `CustomCacheErrorHandler` перехватывает
   исключения кэша и прозрачно переключает запросы на PostgreSQL без возврата `5xx` ошибок пользователям.
2. **Метрики и Дашборды (RED / Four Golden Signals):**
    * Приложение экспортирует JVM- и бизнес-метрики (`MentorFlowMetrics`) в **VictoriaMetrics**, а состояние БД
      отслеживается через `postgres_exporter`.
    * В **Grafana** собраны дашборды (`k8s/monitoring/grafana-mentorflow-dashboard.json`) для контроля **RED-метрик** (
      Rate, Errors, Duration), SLA, ресурсов JVM и производительности PostgreSQL.
3. **Централизованное логирование:** Логи подов собираются агентом **Vector** (`k8s/logging/vector.toml`) и отправляются
   в **VictoriaLogs**.
4. **SLI/SLO Probing & Alerting:**
    * Синтетический пробер (`k8s/slo/prober.py`) непрерывно проверяет критические пользовательские сценарии для расчета
      SLI/SLO.
    * Правила в `vmalert` отслеживают аномалии как по метрикам (`k8s/alerts/alerts-metrics.yml`), так и по логам (
      `k8s/logging/alerts-logs.yml`), маршрутизируя инциденты в **Alertmanager**.
5. **Chaos Engineering (`com.mukminov.chaos`):**
    * Фильтр `ChaosSimulationFilter` и REST API `ChaosController` позволяют в рантайме инжектировать искусственные
      задержки (latency) и HTTP-ошибки для проверки срабатывания алертов и контроля выжигания Error Budget под
      нагрузкой (`load_generator.py`, `db_load_generator.ps1`).

---

## 📊 Визуализация и мониторинг (Grafana)

|                   RED / Four Golden Signals                    |              Контроль SLA и деградации               |
|:--------------------------------------------------------------:|:----------------------------------------------------:|
| ![RED Golden Signals](./images/grafana_red_golden_signals.png) | ![SLA RED Dashboard](./images/dashboard_sla_red.png) |

|                       JVM Runtime и бизнес-метрики                       |           Мониторинг PostgreSQL (`postgres_exporter`)            |
|:------------------------------------------------------------------------:|:----------------------------------------------------------------:|
| ![Runtime and Business Metrics](./images/dashboard_runtime_business.png) | ![PostgreSQL Exporter](./images/grafana_postgres_exporter_1.png) |

---

## 📚 Архитектурная документация и SRE-кейсы

Подробный разбор проектирования, конфигураций и экспериментов вынесен в директорию [`docs/`](./docs):
* [Адаптация приложения под методологию 12-Factor App](./docs/Отчёт-12факторов.md)
* [Оркестрация и развертывание в Kubernetes (Kustomize)](./docs/Отчёт-кубер.md)
* [Сбор метрик приложения и инфраструктуры (VictoriaMetrics & vmagent)](./docs/Отчёт-метрики.md)
* [Пайплайн сбора и анализа логов (Vector & VictoriaLogs)](./docs/Отчёт-сбор-логов.md)
* [Проектирование SLI / SLO / SLA и синтетический пробинг](./docs/Отчёт-сли-сло-сла.md)
* [Настройка правил алертинга и Alertmanager](./docs/Отчёт-алертинг.md)
* [Визуализация в Grafana: дашборды RED / USE / Four Golden Signals и PostgreSQL Exporter](./docs/Отчёт-графана.md)
* [Стратегии деплоя в Kubernetes: Rolling, Blue/Green, Canary, A/B и Shadow (Gateway API / Envoy Gateway)](./docs/Отчёт-стратегии-деплоя.md)
* [Распределение HTTP-трафика 90/10 между версиями v1 и v2 через Kubernetes Gateway API](./docs/Отчёт-gateway-api.md)

---

## ☸️ Запуск в Kubernetes (Minikube)

Манифесты структурированы через **Kustomize**: приложение и БД (`k8s/app`), мониторинг и Grafana (`k8s/monitoring`),
логирование (`k8s/logging`), алертинг (`k8s/alerts`) и SLO-пробер (`k8s/slo`).

1. Укажите ваш токен GitHub в `k8s/app/config.yml`.
2. Примените все манифесты одной командой:
```bash
   kubectl apply -k k8s/
```

3. Дождитесь перехода подов в статус `Running` (миграции Flyway применяются автоматически через Job `migration.yml`):

```bash
kubectl get pods -n mentorflow -w
```

4. Откройте веб-интерфейс приложения:

```bash
minikube service mentorflow-service -n mentorflow
```

Удаление ресурсов кластера: `kubectl delete -k k8s/`.

---

## 🚀 Локальный запуск (Docker Compose)

1. Создайте файл `.env` из шаблона `.env_dist` и укажите `GITHUB_TOKEN`:

```bash
cp .env_dist .env

```

*(Опционально)* Для хранения сессий в памяти вместо Redis добавьте в `.env`: `SPRING_PROFILES_ACTIVE=local`.

2. Соберите и запустите контейнеры:
```bash
docker-compose up -d --build
```

**Доступные эндпоинты:**

* Веб-интерфейс: [http://localhost:8080](http://localhost:8080)
* Healthcheck (Actuator): [http://localhost:8080/actuator/health](http://localhost:8080/actuator/health)
* Prometheus Metrics: [http://localhost:8080/actuator/prometheus](http://localhost:8080/actuator/prometheus)
* PostgreSQL: `localhost:5433` | Redis: `localhost:6379`

Остановка: `docker-compose down`.
