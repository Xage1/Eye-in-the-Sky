# Downloads real moon maps (NASA / JPL / USGS, via NASA 3D Resources), resizes them to 2048x1024
# and saves them as assets\textures\moons\<name>.jpg. Run from the android folder:  .\fetch_moon_textures.ps1
$ErrorActionPreference = "Stop"
$root = "https://assets.science.nasa.gov/content/dam/science/cds/3d/resources/image"
$out = Join-Path $PSScriptRoot "app\src\main\assets\textures\moons"
New-Item -ItemType Directory -Force -Path $out | Out-Null
Add-Type -AssemblyName System.Drawing

$moons = @(
    @("Mars", "Phobos"), @("Mars", "Deimos"),
    @("Jupiter", "Io"), @("Jupiter", "Europa"), @("Jupiter", "Ganymede"), @("Jupiter", "Callisto"),
    @("Saturn", "Mimas"), @("Saturn", "Enceladus"), @("Saturn", "Tethys"), @("Saturn", "Dione"),
    @("Saturn", "Rhea"), @("Saturn", "Titan"), @("Saturn", "Iapetus"), @("Saturn", "Hyperion"),
    @("Uranus", "Miranda"), @("Uranus", "Ariel"), @("Uranus", "Umbriel"), @("Uranus", "Titania"), @("Uranus", "Oberon"),
    @("Neptune", "Triton")
)

$enc = [System.Drawing.Imaging.ImageCodecInfo]::GetImageEncoders() | Where-Object { $_.MimeType -eq "image/jpeg" }
$ok = @()
$missing = @()

foreach ($mm in $moons) {
    $planet = $mm[0]
    $moon = $mm[1]
    $p = $planet.ToLower()
    $m = $moon.ToLower()
    $dest = Join-Path $out ($m + ".jpg")
    if (Test-Path $dest) { Write-Host "have $moon"; $ok += $moon; continue }

    $urls = @(
        ($root + "/" + $p + "---" + $m + "/" + $planet + "%20-%20" + $moon + ".jpg"),
        ($root + "/" + $p + "---" + $m + "-(b)/" + $planet + "%20-%20" + $moon + "%20(B).jpg"),
        ($root + "/" + $p + "---" + $m + "-(a)/" + $planet + "%20-%20" + $moon + "%20(A).jpg")
    )
    $tmp = Join-Path $env:TEMP ("moon_" + $m + ".jpg")
    $got = $false
    foreach ($u in $urls) {
        try {
            Invoke-WebRequest -Uri $u -OutFile $tmp -UseBasicParsing -ErrorAction Stop
            $got = $true
            break
        } catch { }
    }
    if (-not $got) { Write-Host "no map found for $moon"; $missing += $moon; continue }

    $src = [System.Drawing.Image]::FromFile($tmp)
    $w = $src.Width
    $h = $src.Height
    $bmp = New-Object System.Drawing.Bitmap 2048, 1024
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.DrawImage($src, 0, 0, 2048, 1024)
    $g.Dispose()
    $src.Dispose()
    $ep = New-Object System.Drawing.Imaging.EncoderParameters 1
    $ep.Param[0] = New-Object System.Drawing.Imaging.EncoderParameter([System.Drawing.Imaging.Encoder]::Quality, [long]92)
    $bmp.Save($dest, $enc, $ep)
    $bmp.Dispose()
    Remove-Item $tmp -Force
    $note = ""
    if ([math]::Abs(($w / $h) - 2.0) -gt 0.1) { $note = "  (source was " + $w + "x" + $h + ", not 2:1, so it may look stretched)" }
    Write-Host ("saved " + $moon + "  from " + $w + "x" + $h + $note)
    $ok += $moon
}

$lic = Join-Path $PSScriptRoot "app\src\main\assets\licenses.txt"
if (Test-Path $lic) {
    $cur = [System.IO.File]::ReadAllText($lic)
    if ($cur -notmatch "NASA 3D Resources") {
        $txt = "`r`n`r`nMoon maps: NASA / JPL-Caltech / USGS planetary maps, from NASA 3D Resources (science.nasa.gov/3d-resources). Detail added in the app is procedural.`r`n"
        [System.IO.File]::AppendAllText($lic, $txt, (New-Object System.Text.UTF8Encoding($false)))
        Write-Host "credit added to licenses.txt"
    }
}

Write-Host ""
Write-Host ("Done: " + $ok.Count + " maps in place.")
if ($missing.Count -gt 0) { Write-Host ("Not found (they keep the generated surface): " + ($missing -join ", ")) }
