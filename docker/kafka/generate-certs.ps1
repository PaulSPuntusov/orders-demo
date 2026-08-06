# Генерация новых самоподписанных сертификатов для локальной Kafka с SSL.
# Запуск из корня проекта:  powershell -ExecutionPolicy Bypass -File docker\kafka\generate-certs.ps1
# Требуется keytool из установленного JDK (есть в JAVA_HOME\bin).

$ErrorActionPreference = "Stop"

$pass       = "demopass"
$validity   = 3650
$serverDir  = Join-Path $PSScriptRoot "certs"          # монтируется в контейнер Kafka
$clientDir  = Join-Path $PSScriptRoot "../../certs"    # используется тестами (KAFKA_*_LOCATION)

# keytool берём из JAVA_HOME — имя файла зависит от ОС, поэтому пробуем оба.
# Скрипт запускается и на Windows, и на Linux-раннере GitHub Actions через pwsh.
$keytool = "keytool"
if ($env:JAVA_HOME) {
    foreach ($candidate in @("bin/keytool.exe", "bin/keytool")) {
        $path = Join-Path $env:JAVA_HOME $candidate
        if (Test-Path $path) { $keytool = $path; break }
    }
}
if (-not (Get-Command $keytool -ErrorAction SilentlyContinue)) {
    throw "Не найден keytool. Задайте JAVA_HOME или добавьте keytool в PATH."
}

New-Item -ItemType Directory -Force -Path $serverDir, $clientDir | Out-Null
Get-ChildItem $serverDir, $clientDir -Filter *.jks -ErrorAction SilentlyContinue | Remove-Item -Force
Get-ChildItem $serverDir -Filter *.cer -ErrorAction SilentlyContinue | Remove-Item -Force

$serverKeystore = Join-Path $serverDir "kafka.keystore.jks"
$serverTrust    = Join-Path $serverDir "kafka.truststore.jks"
$serverCert     = Join-Path $serverDir "kafka.cer"
$clientKeystore = Join-Path $clientDir "client.keystore.jks"
$clientTrust    = Join-Path $clientDir "client.truststore.jks"
$clientCert     = Join-Path $serverDir "client.cer"

Write-Host "1/5 Ключевая пара брокера"
& $keytool -genkeypair -alias kafka -keyalg RSA -keysize 2048 -validity $validity `
    -dname "CN=localhost, OU=demo, O=demo, L=Moscow, C=RU" `
    -ext "SAN=DNS:localhost,DNS:kafka,IP:127.0.0.1" `
    -keystore $serverKeystore -storepass $pass -keypass $pass -storetype JKS

Write-Host "2/5 Экспорт сертификата брокера"
& $keytool -exportcert -alias kafka -rfc -file $serverCert -keystore $serverKeystore -storepass $pass

Write-Host "3/5 Ключевая пара клиента"
& $keytool -genkeypair -alias client -keyalg RSA -keysize 2048 -validity $validity `
    -dname "CN=demo-client, OU=demo, O=demo, L=Moscow, C=RU" `
    -keystore $clientKeystore -storepass $pass -keypass $pass -storetype JKS
& $keytool -exportcert -alias client -rfc -file $clientCert -keystore $clientKeystore -storepass $pass

Write-Host "4/5 Truststore клиента (доверяем брокеру)"
& $keytool -importcert -noprompt -alias kafka -file $serverCert -keystore $clientTrust -storepass $pass -storetype JKS

Write-Host "5/5 Truststore брокера (доверяем клиенту)"
& $keytool -importcert -noprompt -alias client -file $clientCert -keystore $serverTrust -storepass $pass -storetype JKS

Write-Host ""
Write-Host "Готово. Файлы:"
Get-ChildItem $serverDir, $clientDir -Filter *.jks | ForEach-Object { "  " + $_.FullName }
Write-Host ""
Write-Host "Пароль хранилищ: $pass  (он же KAFKA_CERTIFICATE_PASSWORD в docker-compose.yml)"

# Пароли для образа apache/kafka передаются файлами, а не переменными окружения
foreach ($credFile in @("keystore_creds", "key_creds", "truststore_creds")) {
    Set-Content -Path (Join-Path $serverDir $credFile) -Value $pass -NoNewline -Encoding ascii
}
Write-Host "Файлы-креденшелы созданы: keystore_creds, key_creds, truststore_creds"