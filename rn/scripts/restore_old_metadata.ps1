Add-Type -AssemblyName System.IO.Compression.FileSystem
$apk = 'E:\Dev\RnUnityTest\tmp_base.apk'
$entryPath = 'assets/bin/Data/Managed/Metadata/global-metadata.dat'
$dest = 'E:\Dev\RnUnityTest\android\unityLibrary\src\main\assets\bin\Data\Managed\Metadata\global-metadata.dat'
$bak = 'E:\Dev\RnUnityTest\android\unityLibrary\src\main\assets\bin\Data\Managed\Metadata\global-metadata.dat.bak_new'
Copy-Item $dest $bak -Force
$zip = [System.IO.Compression.ZipFile]::OpenRead($apk)
$entry = $zip.Entries | Where-Object { $_.FullName -eq $entryPath }
if ($null -eq $entry) { throw 'metadata entry not found in apk' }
[System.IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $dest, $true)
$zip.Dispose()
Write-Output 'Replaced metadata with apk version.'
Get-FileHash -Algorithm SHA256 $dest | Select-Object -ExpandProperty Hash
