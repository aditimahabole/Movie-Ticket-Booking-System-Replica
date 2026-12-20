# Tests Redis features: cache, rate limit (event-service started with HOLD_RATE_LIMIT=5), locks in Redis.
$ProgressPreference = 'SilentlyContinue'
$U = 'http://localhost:8081'; $E = 'http://localhost:8092'
$docker = 'C:\Program Files\Docker\Docker\resources\bin\docker.exe'
function Call($method, $url, $body, $token) {
    $h = @{ 'Content-Type' = 'application/json' }
    if ($token) { $h['Authorization'] = "Bearer $token" }
    try {
        $r = Invoke-WebRequest -Method $method -Uri $url -Headers $h -Body ($body | ConvertTo-Json -Depth 5) -UseBasicParsing
        return @{ code = [int]$r.StatusCode; body = $r.Content; headers = $r.Headers }
    } catch {
        $resp = $_.Exception.Response
        $sr = New-Object IO.StreamReader($resp.GetResponseStream())
        return @{ code = [int]$resp.StatusCode; body = $sr.ReadToEnd(); headers = $resp.Headers }
    }
}
Call POST "$U/api/v1/users" @{ name = 'R'; email = 'redis@x.com'; password = 'secret123' } $null | Out-Null
$tok = ((Call POST "$U/api/v1/auth/login" @{ email = 'redis@x.com'; password = 'secret123' } $null).body | ConvertFrom-Json).accessToken

# ---- CACHE ----
& $docker exec bme-redis redis-cli FLUSHALL | Out-Null
$ev = (Call POST "$E/api/v1/events" @{ title = 'Cache Test'; category = 'COMEDY'; startTime = '2027-02-01T20:00:00'; durationMinutes = 90; venueName = 'Canvas'; city = 'Mumbai' } $tok).body | ConvertFrom-Json
$id = $ev.id
$t1 = Measure-Command { Call GET "$E/api/v1/events/$id" $null $null | Out-Null }
$t2 = Measure-Command { Call GET "$E/api/v1/events/$id" $null $null | Out-Null }
$keys = & $docker exec bme-redis redis-cli KEYS 'events::*'
$ttl = & $docker exec bme-redis redis-cli TTL "events::$id"
"A. cache: 1st GET (DB) $([int]$t1.TotalMilliseconds)ms, 2nd GET (Redis) $([int]$t2.TotalMilliseconds)ms, keys=[$keys], ttl=${ttl}s"

Call PUT "$E/api/v1/events/$id" @{ title = 'Cache Test UPDATED'; category = 'COMEDY'; startTime = '2027-02-01T20:00:00'; durationMinutes = 90; venueName = 'Canvas'; city = 'Mumbai' } $tok | Out-Null
$after = ((Call GET "$E/api/v1/events/$id" $null $null).body | ConvertFrom-Json).title
"B. after PUT (@CachePut) GET returns: '$after'"

Call DELETE "$E/api/v1/events/$id" $null $tok | Out-Null
$exists = & $docker exec bme-redis redis-cli EXISTS "events::$id"
$gone = (Call GET "$E/api/v1/events/$id" $null $null).code
"C. after DELETE (@CacheEvict): key exists=$exists, GET -> [$gone]"

# ---- RATE LIMIT (limit 5/min) ----
$ev2 = (Call POST "$E/api/v1/events" @{ title = 'RL'; category = 'MOVIE'; startTime = '2027-02-01T20:00:00'; durationMinutes = 90; venueName = 'X'; city = 'Pune' } $tok).body | ConvertFrom-Json
$show = (Call POST "$E/api/v1/events/$($ev2.id)/shows" @{ startTime = '2027-02-01T20:00:00'; screenName = 'S1'; pricing = @{ silver = 100; gold = 200; platinum = 300 }; layout = @{ rows = 3; seatsPerRow = 10; silverRows = 1; goldRows = 1 } } $tok).body | ConvertFrom-Json
$codes = @()
$last = $null
foreach ($i in 1..7) {
    $last = Call POST "$E/api/v1/shows/$($show.id)/holds" @{ seatNumbers = @("B$i") } $tok
    $codes += $last.code
}
"D. 7 holds in a row (limit 5/min): $($codes -join ', ')  Retry-After=$($last.headers['Retry-After'])s"
"   body: $($last.body)"
$rl = & $docker exec bme-redis redis-cli --scan --pattern 'rl:*'
"E. rate-limit key in Redis: $rl = $(& $docker exec bme-redis redis-cli GET $rl)"

# ---- LOCK keys are short-lived ----
$locks = & $docker exec bme-redis redis-cli --scan --pattern 'seatlock:*'
"F. leftover seat locks after requests finished: [$locks] (empty = released in finally)"
