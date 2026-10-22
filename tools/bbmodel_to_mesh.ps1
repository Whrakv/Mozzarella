# Convert a Blockbench free-format (format_version 5, box_uv:false) bbmodel
# into MotorcycleMesh.java (BakedQuad list rendered via VertexConsumer.putBulkData).
# Usage: & tools/bbmodel_to_mesh.ps1 -BbModel <path> -Out <path> [-TexSize 128]
# NOTE: keep this file ASCII-only; Windows PowerShell 5.1 reads no-BOM files as ANSI.
param(
    [Parameter(Mandatory = $true)][string]$BbModel,
    [Parameter(Mandatory = $true)][string]$Out,
    [int]$TexSize = 128
)

$ErrorActionPreference = 'Stop'
$inv = [System.Globalization.CultureInfo]::InvariantCulture

$json = Get-Content $BbModel -Raw -Encoding UTF8 | ConvertFrom-Json
$elements = @($json.elements)

function Rot([double[]]$p, [double]$deg, [int]$axis) {
    $r = $deg * [Math]::PI / 180.0
    $c = [Math]::Cos($r); $s = [Math]::Sin($r)
    $x = [double]$p[0]; $y = [double]$p[1]; $z = [double]$p[2]
    $rx = $x; $ry = $y; $rz = $z
    if ($axis -eq 0) { $ry = $y * $c - $z * $s; $rz = $y * $s + $z * $c }          # X
    elseif ($axis -eq 1) { $rx = $x * $c + $z * $s; $rz = -$x * $s + $z * $c }     # Y
    elseif ($axis -eq 2) { $rx = $x * $c - $y * $s; $ry = $x * $s + $y * $c }      # Z
    @($rx, $ry, $rz)
}

# element-local vertex -> world coords: apply element rotation (X->Y->Z), then add origin
$transformed = @{}
$allPoints = New-Object System.Collections.Generic.List[object]
for ($i = 0; $i -lt $elements.Count; $i++) {
    $e = $elements[$i]
    $rot = @($e.rotation[0], $e.rotation[1], $e.rotation[2])
    $map = @{}
    foreach ($vp in $e.vertices.PSObject.Properties) {
        $v = @(([double]($vp.Value[0])), ([double]($vp.Value[1])), ([double]($vp.Value[2])))
        for ($a = 0; $a -lt 3; $a++) { if ($rot[$a] -ne 0) { $v = Rot $v ([double]($rot[$a])) $a } }
        $v = @(($v[0] + [double]($e.origin[0])), ($v[1] + [double]($e.origin[1])), ($v[2] + [double]($e.origin[2])))
        $map[$vp.Name] = $v
        $null = $allPoints.Add($v)
    }
    $transformed[$i] = $map
}

# global bounds -> centering offsets
$minX = [double]::MaxValue; $maxX = [double]::MinValue
$minY = [double]::MaxValue; $maxY = [double]::MinValue
$minZ = [double]::MaxValue; $maxZ = [double]::MinValue
foreach ($p in $allPoints) {
    if ($p[0] -lt $minX) { $minX = $p[0] }; if ($p[0] -gt $maxX) { $maxX = $p[0] }
    if ($p[1] -lt $minY) { $minY = $p[1] }; if ($p[1] -gt $maxY) { $maxY = $p[1] }
    if ($p[2] -lt $minZ) { $minZ = $p[2] }; if ($p[2] -gt $maxZ) { $maxZ = $p[2] }
}
$offX = -($minX + $maxX) / 2.0
$offY = -$minY
$offZ = -($minZ + $maxZ) / 2.0
Write-Host ("bounds x[{0}..{1}] y[{2}..{3}] z[{4}..{5}]" -f $minX, $maxX, $minY, $maxY, $minZ, $maxZ)

$S = 1.0 / 16.0

function Fmt([double]$d) {
    return $d.ToString('0.######', $inv)
}

# global transform: rotate -90 deg around Y (model +X forward -> world +Z forward), center, scale 1/16
function World([double[]]$p) {
    $x = -($p[2]); $z = $p[0]; $y = $p[1]
    $x = ($x + $offX) * $S; $y = ($y + $offY) * $S; $z = ($z + $offZ) * $S
    return @($x, $y, $z)
}

$sb = New-Object System.Text.StringBuilder
[void]$sb.AppendLine('package com.mozzarella.client.model;')
[void]$sb.AppendLine('')
[void]$sb.AppendLine('import java.util.List;')
[void]$sb.AppendLine('import net.minecraft.client.renderer.block.model.BakedQuad;')
[void]$sb.AppendLine('import net.minecraft.core.Direction;')
[void]$sb.AppendLine('')
[void]$sb.AppendLine('/**')
[void]$sb.AppendLine(' * Meituan motorcycle mesh, generated from Rescources/meituan/motorcycle.bbmodel')
[void]$sb.AppendLine(' * by tools/bbmodel_to_mesh.ps1. Do not edit by hand.')
[void]$sb.AppendLine(' * Rendered with VertexConsumer.putBulkData (see MotorcycleRenderer).')
[void]$sb.AppendLine(' */')
[void]$sb.AppendLine('public final class MotorcycleMesh {')
[void]$sb.AppendLine('')
[void]$sb.AppendLine('    public static final List<BakedQuad> QUADS = List.of(')

$quadCount = 0
$quadLines = New-Object System.Collections.Generic.List[string]
for ($i = 0; $i -lt $elements.Count; $i++) {
    $e = $elements[$i]
    foreach ($fp in $e.faces.PSObject.Properties) {
        $face = $fp.Value
        $order = @($face.vertices)
        if ($order.Count -lt 3) { continue }
        $uvMap = $face.uv
        if ($order.Count -eq 3) { $order += $order[2] }
        $parts = @()
        foreach ($vn in $order) {
            $p = World $transformed[$i][$vn]
            $u = 0.0; $v = 0.0
            foreach ($uvp in $uvMap.PSObject.Properties) {
                if ($uvp.Name -eq $vn) { $u = [double]$uvp.Value[0]; $v = [double]$uvp.Value[1]; break }
            }
            $u = $u / $TexSize; $v = $v / $TexSize
            $parts += ('v({0}f,{1}f,{2}f,{3}f,{4}f)' -f (Fmt $p[0]), (Fmt $p[1]), (Fmt $p[2]), (Fmt $u), (Fmt $v))
        }
        $quadLines.Add('        quad(' + ($parts -join ', ') + ')')
        $quadCount++
    }
}
[void]$sb.AppendLine(($quadLines -join ',' + "`n"))

[void]$sb.AppendLine('    );')
[void]$sb.AppendLine('')
[void]$sb.AppendLine('    private static int[] v(float x, float y, float z, float u, float v) {')
[void]$sb.AppendLine('        return new int[] {')
[void]$sb.AppendLine('                Float.floatToRawIntBits(x), Float.floatToRawIntBits(y), Float.floatToRawIntBits(z),')
[void]$sb.AppendLine('                0xFFFFFFFF,')
[void]$sb.AppendLine('                Float.floatToRawIntBits(u), Float.floatToRawIntBits(v),')
[void]$sb.AppendLine('                0, 0')
[void]$sb.AppendLine('        };')
[void]$sb.AppendLine('    }')
[void]$sb.AppendLine('')
[void]$sb.AppendLine('    private static BakedQuad quad(int[]... verts) {')
[void]$sb.AppendLine('        int[] packed = new int[verts.length * 8];')
[void]$sb.AppendLine('        for (int i = 0; i < verts.length; i++) {')
[void]$sb.AppendLine('            System.arraycopy(verts[i], 0, packed, i * 8, 8);')
[void]$sb.AppendLine('        }')
[void]$sb.AppendLine('        return new BakedQuad(packed, 0, Direction.UP, null, false);')
[void]$sb.AppendLine('    }')
[void]$sb.AppendLine('')
[void]$sb.AppendLine('    private MotorcycleMesh() {')
[void]$sb.AppendLine('    }')
[void]$sb.AppendLine('}')

$dir = Split-Path $Out -Parent
if (-not (Test-Path $dir)) { New-Item -ItemType Directory -Path $dir -Force | Out-Null }
[System.IO.File]::WriteAllText($Out, $sb.ToString(), (New-Object System.Text.UTF8Encoding($false)))
Write-Host "Generated $Out with $quadCount quads"
