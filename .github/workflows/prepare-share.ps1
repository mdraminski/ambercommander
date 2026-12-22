Add-Type -AssemblyName System.Windows.Forms
Get-Process | Where-Object { $_.MainWindowTitle } | Select-Object Name,MainWindowTitle
Get-AppxPackage | ForEach-Object {
  $manifest = Get-AppxPackageManifest $_ -ErrorAction SilentlyContinue
  if ($manifest.OuterXml -match "windows.shareTarget") { Write-Host "Share target:" $_.Name }
}
if (Get-Process CloudExperienceHostBroker -ErrorAction SilentlyContinue) {
  $shell = New-Object -ComObject WScript.Shell
  if ($shell.AppActivate('Microsoft account')) {
    Start-Sleep -Milliseconds 300
    [System.Windows.Forms.SendKeys]::SendWait('%{F4}')
    Start-Sleep -Seconds 2
  }
}
