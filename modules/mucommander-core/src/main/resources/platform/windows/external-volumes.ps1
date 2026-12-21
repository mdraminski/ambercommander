param([string] $DeviceToken)

$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)

function Get-RemovalDevice([string] $InstanceId) {
    for ($depth = 0; $depth -lt 8 -and $InstanceId; $depth++) {
        $capabilities = Get-PnpDeviceProperty -InstanceId $InstanceId -KeyName 'DEVPKEY_Device_Capabilities' -ErrorAction SilentlyContinue
        # CM_DEVCAP_REMOVABLE identifies the node Windows can safely remove from its parent.
        if ($capabilities -and ([uint32]$capabilities.Data -band 4)) {
            return $InstanceId
        }
        # Stop at the USB device boundary, rather than considering its upstream hub.
        if ($InstanceId -match '^USB\\VID_' -and $InstanceId -notmatch '&MI_[0-9A-F]{2}\\') {
            break
        }
        $parent = Get-PnpDeviceProperty -InstanceId $InstanceId -KeyName 'DEVPKEY_Device_Parent' -ErrorAction SilentlyContinue
        $InstanceId = $parent.Data
    }
}

if ($DeviceToken) {
    # The identifier is encoded data from the inventory. It is never interpreted as script text.
    $instanceId = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($DeviceToken))
    Add-Type -TypeDefinition @'
using System.Runtime.InteropServices;
using System.Text;
public static class AmberDiskRemoval {
    [DllImport("cfgmgr32.dll", CharSet = CharSet.Unicode, ExactSpelling = true)]
    public static extern uint CM_Locate_DevNodeW(out uint node, string instanceId, uint flags);
    [DllImport("cfgmgr32.dll", CharSet = CharSet.Unicode, ExactSpelling = true)]
    public static extern uint CM_Request_Device_EjectW(uint node, out int vetoType, StringBuilder vetoName,
                                                      uint length, uint flags);
}
'@
    [uint32]$node = 0
    [int]$veto = 0
    $vetoName = New-Object System.Text.StringBuilder 512
    $result = [AmberDiskRemoval]::CM_Locate_DevNodeW([ref]$node, $instanceId, 0)
    if ($result -ne 0) { throw "Windows could not locate the device (CONFIGRET $result)." }
    $result = [AmberDiskRemoval]::CM_Request_Device_EjectW($node, [ref]$veto, $vetoName, 512, 0)
    if ($result -ne 0) { throw "Windows refused safe removal (CONFIGRET $result, veto $veto)." }
    return
}

$deviceByIndex = @{}
Get-CimInstance -ClassName Win32_DiskDrive | ForEach-Object {
    $deviceByIndex[[int]$_.Index] = $_.PNPDeviceID
}
$blocked = @{}
$entries = @(
    foreach ($disk in Get-Disk) {
        if ($disk.BusType -notin @('USB', 'SD', 'MMC', '1394')) { continue }
        $deviceId = $deviceByIndex[[int]$disk.Number]
        if (!$deviceId) { continue }
        $removalDevice = Get-RemovalDevice $deviceId
        if (!$removalDevice) { continue }
        if ($disk.IsBoot -or $disk.IsSystem) {
            $blocked[$removalDevice] = $true
            continue
        }
        if ($disk.IsOffline -or $disk.PartitionStyle -eq 'RAW') { continue }
        foreach ($partition in Get-Partition -DiskNumber $disk.Number) {
            $paths = @($partition.AccessPaths | Where-Object { $_ -match '^[A-Za-z]:\\' } | Sort-Object -Unique)
            if (!$paths.Count) { continue }
            if ($partition.IsBoot -or $partition.IsSystem) {
                $blocked[$removalDevice] = $true
                continue
            }
            $volume = Get-Volume -Partition $partition
            if (!$volume) { throw "Could not enumerate a mounted partition on disk $($disk.Number)." }
            $label = $volume.FileSystemLabel
            if (!$label) { $label = $paths[0].TrimEnd([char]92) }
            [PSCustomObject]@{
                name = [string]$label
                paths = $paths
                device = "$($disk.Number):$($partition.PartitionNumber)"
                uuid = "$($disk.UniqueId):$($volume.UniqueId):$($partition.Offset)"
                physicalDisk = [string]$removalDevice
            }
        }
    }
)
ConvertTo-Json -InputObject @($entries | Where-Object { !$blocked[$_.physicalDisk] }) -Compress
