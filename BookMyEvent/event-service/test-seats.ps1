# End-to-end test for shows, seat map, holds and the race condition.
$ErrorActionPreference = 'Stop'
$U = 'http://localhost:8081'; $E = 'http://localhost:8092'
function Call($method, $url, $body, $token) {
    $h = @{ 'Content-Type' = 'application/json' }
    if ($token) { $h['Authorization'] = "Bearer $token" }
    try {
        $r = Invoke-WebRequest -Method $method -Uri $url -Headers $h -Body ($body | ConvertTo-Json -Depth 5) -UseBasicParsing
        return @{ code = [int]$r.StatusCode; body = $r.Content }
    } catch {
        $resp = $_.Exception.Response
        $sr = New-Object IO.StreamReader($resp.GetResponseStream())
        return @{ code = [int]$resp.StatusCode; body = $sr.ReadToEnd() }
    }
}
function Token($email) {
    Call POST "$U/api/v1/users" @{ name = 'T'; email = $email; password = 'secret123' } $null | Out-Null
    return ((Call POST "$U/api/v1/auth/login" @{ email = $email; password = 'secret123' } $null).body | ConvertFrom-Json).accessToken
}

$alice = Token 'alice@x.com'; $bob = Token 'bob@x.com'

$ev = Call POST "$E/api/v1/events" @{ title = 'Dune 3'; category = 'MOVIE'; startTime = '2027-01-05T18:00:00'; durationMinutes = 150; venueName = 'PVR'; city = 'Pune' } $alice
$eventId = ($ev.body | ConvertFrom-Json).id

$show = Call POST "$E/api/v1/events/$eventId/shows" @{ startTime = '2027-01-05T18:00:00'; screenName = 'Audi 1'; pricing = @{ silver = 200; gold = 350; platinum = 500 }; layout = @{ rows = 5; seatsPerRow = 10; silverRows = 2; goldRows = 2 } } $alice
"1. create show            -> [$($show.code)] $($show.body)"
$showId = ($show.body | ConvertFrom-Json).id

$map = Call GET "$E/api/v1/shows/$showId/seats" $null $null
$seats = $map.body | ConvertFrom-Json
"2. seat map (public)      -> [$($map.code)] $($seats.Count) seats, first=$($seats[0].seatNumber)/$($seats[0].category)/$($seats[0].price), last=$($seats[-1].seatNumber)/$($seats[-1].category)/$($seats[-1].price)"

$h1 = Call POST "$E/api/v1/shows/$showId/holds" @{ seatNumbers = @('A1', 'E10') } $alice
"3. alice holds A1,E10     -> [$($h1.code)] $($h1.body)"

$h2 = Call POST "$E/api/v1/shows/$showId/holds" @{ seatNumbers = @('A1', 'A2') } $bob
"4. bob wants A1,A2        -> [$($h2.code)] $($h2.body)"

$a2 = ((Call GET "$E/api/v1/shows/$showId/seats" $null $null).body | ConvertFrom-Json) | Where-Object seatNumber -eq 'A2'
"5. A2 untouched? (all-or-nothing) -> $($a2.status)"

$bad = Call POST "$E/api/v1/shows/$showId/holds" @{ seatNumbers = @('Z99') } $bob
"6. non-existent seat      -> [$($bad.code)] $($bad.body)"

$noauth = Call POST "$E/api/v1/shows/$showId/holds" @{ seatNumbers = @('B1') } $null
"7. hold without token     -> [$($noauth.code)]"

$rel = Call DELETE "$E/api/v1/shows/$showId/holds" @{ seatNumbers = @('A1') } $bob
$a1 = ((Call GET "$E/api/v1/shows/$showId/seats" $null $null).body | ConvertFrom-Json) | Where-Object seatNumber -eq 'A1'
"8. bob releases alice's A1 -> [$($rel.code)] A1 still $($a1.status) (can't release others' seats)"

# RACE: 20 users fire at the SAME seat concurrently
$users = 1..20 | ForEach-Object { Token "racer$_@x.com" }
$jobs = $users | ForEach-Object {
    $t = $_
    Start-Job -ScriptBlock {
        param($url, $tok)
        try {
            $r = Invoke-WebRequest -Method POST -Uri $url -Headers @{ 'Content-Type' = 'application/json'; Authorization = "Bearer $tok" } -Body '{"seatNumbers":["C5"]}' -UseBasicParsing
            [int]$r.StatusCode
        } catch { [int]$_.Exception.Response.StatusCode }
    } -ArgumentList "$E/api/v1/shows/$showId/holds", $t
}
$codes = $jobs | Wait-Job | Receive-Job
$jobs | Remove-Job
$won = ($codes | Where-Object { $_ -eq 201 }).Count
$lost = ($codes | Where-Object { $_ -eq 409 }).Count
"9. RACE: 20 users -> seat C5 : winners=$won  conflicts(409)=$lost  other=$((20 - $won - $lost))"

$sh = (Call GET "$E/api/v1/shows/$showId" $null $null).body | ConvertFrom-Json
"10. show availability     -> total=$($sh.totalSeats) available=$($sh.availableSeats)"
