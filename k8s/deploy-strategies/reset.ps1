$ns = "mentorflow"
Write-Host "Сбрасываю приложения и HTTPRoute в namespace $ns ..." -ForegroundColor Yellow

kubectl delete httproute --all -n $ns --ignore-not-found
kubectl delete hpa mentorflow-app-hpa -n $ns --ignore-not-found
kubectl delete deployment mentorflow-app mentorflow-app-v1 mentorflow-app-v2 -n $ns --ignore-not-found
kubectl delete service mentorflow-app mentorflow-v1 mentorflow-v2 -n $ns --ignore-not-found

Write-Host "Ожидаю завершения удаления подов..." -ForegroundColor Cyan
kubectl wait --for=delete pod -l app=mentorflow -n $ns --timeout=60s 2>$null

Write-Host "Готово. Gateway, PostgreSQL, Redis и мониторинг на месте." -ForegroundColor Green