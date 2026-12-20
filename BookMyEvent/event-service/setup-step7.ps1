# Moves staged files into booking-service / payment-service and writes configs.
$ErrorActionPreference = 'Stop'
$root = 'D:\Project_Workspace\BookMyEvent'
$gen = "$root\event-service\_gen"
$nl = [Environment]::NewLine

# ---------- booking-service ----------
$bs = "$root\booking-service\src\main\java\com\bookmyevent\bookingservice"
Get-ChildItem "$gen\booking" -Directory | ForEach-Object {
    New-Item -ItemType Directory -Force "$bs\$($_.Name)" | Out-Null
    Copy-Item "$($_.FullName)\*.java" "$bs\$($_.Name)\" -Force
}
# JWT validation classes from event-service (same secret, validate-only)
New-Item -ItemType Directory -Force "$bs\security" | Out-Null
foreach ($f in 'AuthUser.java', 'JwtService.java', 'JwtAuthFilter.java') {
    $c = (Get-Content "$root\event-service\src\main\java\com\bookmyevent\eventservice\security\$f" -Raw).Replace('eventservice', 'bookingservice')
    Set-Content "$bs\security\$f" $c -NoNewline
}
# @EnableScheduling for the outbox publisher
$app = "$bs\BookingServiceApplication.java"
$c = Get-Content $app -Raw
if ($c -notmatch 'EnableScheduling') {
    $c = $c.Replace('import org.springframework.boot.autoconfigure.SpringBootApplication;', "import org.springframework.boot.autoconfigure.SpringBootApplication;${nl}import org.springframework.scheduling.annotation.EnableScheduling;")
    $c = $c.Replace('@SpringBootApplication', "@SpringBootApplication${nl}@EnableScheduling // runs OutboxPublisher")
    Set-Content $app $c -NoNewline
}
# JJWT deps
$jj = ''
foreach ($a in 'jjwt-api', 'jjwt-impl', 'jjwt-jackson') {
    $jj += "`t`t<dependency>${nl}`t`t`t<groupId>io.jsonwebtoken</groupId>${nl}`t`t`t<artifactId>$a</artifactId>${nl}`t`t`t<version>0.12.6</version>${nl}"
    if ($a -ne 'jjwt-api') { $jj += "`t`t`t<scope>runtime</scope>${nl}" }
    $jj += "`t`t</dependency>${nl}"
}
$pom = "$root\booking-service\pom.xml"
$c = Get-Content $pom -Raw
if ($c -notmatch 'jjwt') { $i = $c.LastIndexOf('</dependencies>'); $c = $c.Insert($i, $jj); Set-Content $pom $c -NoNewline }

$res = "$root\booking-service\src\main\resources"
Set-Content "$res\application.properties" @(
    'spring.application.name=booking-service',
    'server.port=${SERVER_PORT:8083}',
    'spring.profiles.active=${SPRING_PROFILES_ACTIVE:dev}',
    'spring.jpa.open-in-view=false',
    '',
    '# Same secret as user-service: tokens issued there are trusted here',
    'jwt.secret=${JWT_SECRET:dev-only-secret-change-me-0123456789abcdef}',
    '',
    '# Synchronous dependency (REST)',
    'event-service.url=${EVENT_SERVICE_URL:http://localhost:8082}',
    '',
    '# ---- Kafka ----',
    'spring.kafka.bootstrap-servers=${KAFKA_BOOTSTRAP:localhost:9092}',
    '# Producer: acks=all -> broker confirms only after the message is safely stored; idempotence -> no duplicates on producer retry',
    'spring.kafka.producer.acks=all',
    'spring.kafka.producer.properties.enable.idempotence=true',
    '# Consumer: start from the earliest offset when the group is new (don''t miss messages)',
    'spring.kafka.consumer.auto-offset-reset=earliest',
    '',
    'outbox.poll-ms=500',
    'logging.level.org.apache.kafka=WARN'
)
Set-Content "$res\application-dev.properties" @(
    'spring.datasource.url=jdbc:h2:mem:bookingdb',
    'spring.jpa.hibernate.ddl-auto=create-drop'
)
Set-Content "$res\application-postgres.properties" @(
    '# Database-per-service: booking-service owns bookingdb',
    'spring.datasource.url=jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${DB_NAME:bookingdb}',
    'spring.datasource.username=${DB_USER:postgres}',
    'spring.datasource.password=${DB_PASSWORD}',
    'spring.jpa.hibernate.ddl-auto=update',
    'spring.datasource.hikari.maximum-pool-size=10'
)

# ---------- payment-service ----------
$ps = "$root\payment-service\src\main\java\com\bookmyevent\paymentservice"
Copy-Item "$gen\payment\PaymentProcessor.java" "$ps\" -Force
Set-Content "$root\payment-service\src\main\resources\application.properties" @(
    'spring.application.name=payment-service',
    '# No web server needed: this service only talks through Kafka',
    'spring.main.web-application-type=none',
    'spring.kafka.bootstrap-servers=${KAFKA_BOOTSTRAP:localhost:9092}',
    'spring.kafka.producer.acks=all',
    'spring.kafka.producer.properties.enable.idempotence=true',
    'spring.kafka.consumer.auto-offset-reset=earliest',
    'spring.data.redis.host=${REDIS_HOST:localhost}',
    'spring.data.redis.port=${REDIS_PORT:6379}',
    '# Mock gateway rule: amounts above this are declined (to test the saga failure path)',
    'payment.fail-above=${PAYMENT_FAIL_ABOVE:5000}',
    'logging.level.org.apache.kafka=WARN',
    'logging.level.io.netty.bootstrap.Bootstrap=ERROR'
)

# ---------- event-service kafka config ----------
$ep = "$root\event-service\src\main\resources\application.properties"
$c = Get-Content $ep -Raw
if ($c -notmatch 'spring.kafka') {
    Add-Content $ep @('', '# Kafka: consumes booking.finalized', 'spring.kafka.bootstrap-servers=${KAFKA_BOOTSTRAP:localhost:9092}', 'spring.kafka.consumer.auto-offset-reset=earliest', 'booking.payment-window-minutes=10', 'logging.level.org.apache.kafka=WARN')
}

Remove-Item $gen -Recurse -Force
'SETUP DONE'
