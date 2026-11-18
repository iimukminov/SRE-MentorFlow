Write-Host "Генератор нагрузки на PostgreSQL запущен (INSERT / UPDATE / DELETE каждые 10 сек). Нажмите Ctrl+C для выхода"

while ($true) {
    $sql = @"
INSERT INTO users (username, password, email)
SELECT 'bench_user_' || i, 'hash', 'bench_' || i || '@test.local'
FROM generate_series(1, 50) AS i;

UPDATE users SET password = 'updated_hash' WHERE username LIKE 'bench_user_%';

DELETE FROM users WHERE username LIKE 'bench_user_%';
"@
    kubectl exec -n mentorflow postgres-statefulset-0 -c postgres -- psql -U postgres -d mentorflow_db -c "$sql" | Out-Null
    Start-Sleep -Seconds 10
}