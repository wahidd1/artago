# Run with ARTAGO open at Home, unlocked, portrait. Screenshots stay in memory.
# Select one device using ANDROID_SERIAL if multiple phones are connected.
$ErrorActionPreference = 'Stop'
function Get-ArtagoTabCenter([string]$label) {
    $xml=(adb exec-out uiautomator dump /dev/tty) -join ''
    $node=[regex]::Match($xml, '<node [^>]*text="'+$label+'"[^>]*package="id.artago.mobile"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"')
    if ($node.Success) {
        $groups=$node.Groups
        [int](([int]$groups[1].Value+[int]$groups[3].Value)/2)
        [int](([int]$groups[2].Value+[int]$groups[4].Value)/2)
    }
}

Add-Type -AssemblyName System.Drawing
function Get-ArtagoImage {
 $data=(adb exec-out "screencap -p | base64") -join ''
 $mem=[IO.MemoryStream]::new([Convert]::FromBase64String($data))
 $src=[Drawing.Image]::FromStream($mem)
 if($src.Width -ge $src.Height){throw 'Portrait orientation required'}
 $script:scaleY=478.0/$src.Height
 $img=[Drawing.Bitmap]::new($src,216,478)
 $src.Dispose();$mem.Dispose()
 return $img
}
$start=Get-ArtagoTabCenter 'Beranda'
$next=Get-ArtagoTabCenter 'Transaksi'
if ($start.Count -ne 2 -or $next.Count -ne 2 -or [Math]::Abs($next[1]-$start[1]) -gt 30) {
    throw 'Open the ARTAGO home tab first.'
}
$x=$start[0];$y=$start[1];$endX=$x+[int](($next[0]-$x)*.24)
if ((Get-ArtagoTabCenter 'Total saldo bulan ini').Count -ne 2){throw 'Scroll Home to the top'}
$before=Get-ArtagoImage
$job=Start-Process adb -ArgumentList "shell input swipe $x $y $endX $y 3000" -PassThru -WindowStyle Hidden
Start-Sleep -Milliseconds 1150
$during=Get-ArtagoImage
if ($job.HasExited -and $job.ExitCode){throw 'Gesture failed'}
$outside=0;$inside=0
for($r=25;$r -lt 456;$r+=2){for($col=4;$col -lt 212;$col+=2){
 $a=$before.GetPixel($col,$r);$b=$during.GetPixel($col,$r)
 if([Math]::Abs($a.G-$b.G) -gt 12){if($r -lt ($y*$scaleY-45)){$outside++}else{$inside++}}
}}
$job.WaitForExit()
$before.Dispose();$during.Dispose()
"changed samples above dock: $outside, dock: $inside"
if ($inside -lt 25){throw 'No visible interaction captured. Retry on an unlocked device.'}
if ($outside -gt 20){throw 'Unexpected changes outside dock. Check for shader bleed or overlapping notifications.'}
