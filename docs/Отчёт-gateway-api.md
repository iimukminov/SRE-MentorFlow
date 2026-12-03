# Отчёт: Распределение HTTP-трафика 90/10 через Kubernetes Gateway API

## 1. Описание стенда и архитектуры

В кластере **Minikube** (namespace `mentorflow`) развёрнуты две независимые версии приложения **`sre-mentorflow`** — `v1.0.0` и `v2.0.0` — на базе общего stateless-стека (`PostgreSQL 16` + `Redis 7`, миграции Flyway выполнены отдельно через Job `mentorflow-migration`).

* Для каждой версии создан собственный `Deployment` (по 2 реплики) и отдельный `Service` типа **`ClusterIP`** (`mentorflow-v1` и `mentorflow-v2`) с непересекающимися селекторами по меткам `app: mentorflow` и `version: v1.0.0` / `v2.0.0`.
* Для маршрутизации HTTP-трафика используется контроллер **Envoy Gateway** (реализация **Kubernetes Gateway API**): `GatewayClass` `eg`, `Gateway` `eg` (HTTP, порт `80`) и `HTTPRoute` `mentorflow-route` с весами **`90`** на `mentorflow-v1` и **`10`** на `mentorflow-v2`.
* Версия обрабатывающего пода определяется через эндпоинт `GET /api/v1/version` (`com.mukminov.version.VersionController`) и HTTP-заголовки `X-App-Version` / `X-Pod-Name` (`VersionHeaderFilter`).

---

## 2. YAML-манифесты и артефакты

Все манифесты и полный лог эксперимента вынесены в директорию [`k8s/gateway-api/`](../k8s/gateway-api):

| Файл | Ресурсы | Назначение |
|---|---|---|
| [`k8s/gateway-api/app-v1.yaml`](../k8s/gateway-api/app-v1.yaml) | `Deployment` `mentorflow-app-v1`, `Service` `mentorflow-v1` (`ClusterIP`) | Версия `v1.0.0`, 2 реплики, порты `80` (HTTP) и `8081` (Actuator), `initContainer` ожидания миграций, пробы `startup`/`readiness`/`liveness` |
| [`k8s/gateway-api/app-v2.yaml`](../k8s/gateway-api/app-v2.yaml) | `Deployment` `mentorflow-app-v2`, `Service` `mentorflow-v2` (`ClusterIP`) | Версия `v2.0.0`, 2 реплики, изолированный селектор `version: v2.0.0` |
| [`k8s/gateway-api/gateway.yaml`](../k8s/gateway-api/gateway.yaml) | `GatewayClass` `eg`, `Gateway` `eg` | Точка входа Envoy Gateway в namespace `mentorflow` (listener HTTP на порту `80`) |
| [`k8s/gateway-api/httproute-90-10.yaml`](../k8s/gateway-api/httproute-90-10.yaml) | `HTTPRoute` `mentorflow-route` | Правило `PathPrefix: /` с весами `weight: 90` (`mentorflow-v1`) и `weight: 10` (`mentorflow-v2`) |
| [`k8s/gateway-api/results-200.log`](../k8s/gateway-api/results-200.log) | Лог эксперимента | Полный протокол отправки 200 HTTP-запросов с версией, заголовком и именем пода |

---

## 3. Проверка развёрнутых ресурсов в Minikube

Применение манифестов:
```powershell
kubectl apply -f k8s/gateway-api/
```

Состояние ресурсов (`kubectl get deploy,pods,svc,gateway,httproute -n mentorflow`):
```text
NAME                                READY   UP-TO-DATE   AVAILABLE   AGE
deployment.apps/mentorflow-app-v1   2/2     2            2           54s
deployment.apps/mentorflow-app-v2   2/2     2            2           54s

NAME                                     READY   STATUS      RESTARTS   AGE
pod/mentorflow-app-v1-5c697bb98f-grgg7   1/1     Running     0          54s
pod/mentorflow-app-v1-5c697bb98f-gsxxj   1/1     Running     0          54s
pod/mentorflow-app-v2-864949f8-62xsm     1/1     Running     0          54s
pod/mentorflow-app-v2-864949f8-jkbjm     1/1     Running     0          54s
pod/postgres-statefulset-0               2/2     Running     16         38d
pod/redis-statefulset-0                  1/1     Running     9          45d

NAME                    TYPE        CLUSTER-IP       EXTERNAL-IP   PORT(S)             AGE
service/mentorflow-v1   ClusterIP   10.107.96.75     <none>        80/TCP,8081/TCP     54s
service/mentorflow-v2   ClusterIP   10.104.117.169   <none>        80/TCP,8081/TCP     54s

NAME                                   CLASS   ADDRESS   PROGRAMMED   AGE
gateway.gateway.networking.k8s.io/eg   eg                False        10d

NAME                                                   HOSTNAMES   AGE
httproute.gateway.networking.k8s.io/mentorflow-route               53s
```

Статус `HTTPRoute` (`kubectl describe httproute mentorflow-route -n mentorflow`):
* `Accepted: True` (`Route is accepted`)
* `ResolvedRefs: True` (`Resolved all the Object references for the Route`)
* Контроллер: `gateway.envoyproxy.io/gatewayclass-controller`

*(Примечание: `PROGRAMMED: False` у `Gateway` в Minikube связано только с отсутствием внешнего `LoadBalancer` IP без `minikube tunnel`; сам датаплейн Envoy Proxy `envoy-mentorflow-eg-1ed89b59` работает в статусе `2/2 Running` и принимает трафик через `port-forward`.)*

---

## 4. Результаты отправки 200 HTTP-запросов

Проброс порта к прокси Envoy Gateway и отправка 200 запросов:
```powershell
kubectl port-forward -n envoy-gateway-system svc/envoy-mentorflow-eg-1ed89b59 8888:80
py k8s/deploy-strategies/traffic.py --url http://localhost:8888/api/v1/version --count 200 --rate 0.05 --log k8s/gateway-api/results-200.log
```

### Сводная таблица распределения

| Версия | Service (`ClusterIP`) | Заданный вес | Ожидаемо (из 200) | Фактически ответов | Фактическая доля | Ошибок |
|---|---|---:|---:|---:|---:|---:|
| **`v1.0.0`** | `mentorflow-v1` (`10.107.96.75`) | **90%** | 180 | **180** | **90.0%** | 0 |
| **`v2.0.0`** | `mentorflow-v2` (`10.104.117.169`) | **10%** | 20 | **20** | **10.0%** | 0 |
| **Итого** | — | **100%** | **200** | **200** | **100.0%** | **0** |

### Детализация по подам

| Версия | Под | Количество ответов |
|---|---|---:|
| `v1.0.0` | `mentorflow-app-v1-5c697bb98f-grgg7` | 103 |
| `v1.0.0` | `mentorflow-app-v1-5c697bb98f-gsxxj` | 77 |
| `v2.0.0` | `mentorflow-app-v2-864949f8-jkbjm` | 13 |
| `v2.0.0` | `mentorflow-app-v2-864949f8-62xsm` | 7 |

### Фрагмент сырого вывода ([`k8s/gateway-api/results-200.log`](../k8s/gateway-api/results-200.log))

```text
Target: http://localhost:8888/api/v1/version | Interval: 0.05s | Headers: {}
-------------------------------------------------------------------------------------
14:25:21 | HTTP 200 | Version: v1.0.0 (Hdr: v1.0.0) | Pod: mentorflow-app-v1-5c697bb98f-gsxxj | Group: default
14:25:21 | HTTP 200 | Version: v1.0.0 (Hdr: v1.0.0) | Pod: mentorflow-app-v1-5c697bb98f-grgg7 | Group: default
...
14:25:22 | HTTP 200 | Version: v2.0.0 (Hdr: v2.0.0) | Pod: mentorflow-app-v2-864949f8-62xsm | Group: default
14:25:22 | HTTP 200 | Version: v1.0.0 (Hdr: v1.0.0) | Pod: mentorflow-app-v1-5c697bb98f-grgg7 | Group: default
14:25:22 | HTTP 200 | Version: v1.0.0 (Hdr: v1.0.0) | Pod: mentorflow-app-v1-5c697bb98f-gsxxj | Group: default
14:25:22 | HTTP 200 | Version: v2.0.0 (Hdr: v2.0.0) | Pod: mentorflow-app-v2-864949f8-jkbjm | Group: default
...
14:25:37 | HTTP 200 | Version: v1.0.0 (Hdr: v1.0.0) | Pod: mentorflow-app-v1-5c697bb98f-grgg7 | Group: default
-------------------------------------------------------------------------------------
SUMMARY | Total: 200 | Errors: 0 | v1.0.0: 180 (90.0%) | v2.0.0: 20 (10.0%)
```

---

## 5. Вывод

Фактическое распределение HTTP-трафика на выборке из 200 запросов составило **180 ответов (90.0%) от `v1.0.0`** и **20 ответов (10.0%) от `v2.0.0`** при нулевом числе ошибок (`Errors: 0`), что **точно соответствует** заданным в `HTTPRoute` весам `90/10` (для выборки $n = 200$ при $p = 0.1$ ожидаемое стандартное отклонение составляет $\sigma = \sqrt{200 \cdot 0.9 \cdot 0.1} \approx 4.24$ запроса, или $\approx 2.1\%$, и результат попал ровно в математическое ожидание).

Кроме того, трафик внутри каждой версии распределялся между обеими репликами (`103 / 77` для `v1` и `13 / 7` для `v2`). Это подтверждает, что Envoy Gateway корректно выполняет L7-балансировку на уровне каждого HTTP-запроса независимо от количества подов в `Deployment` и поддерживает изоляцию версий через отдельные `ClusterIP`-сервисы.
