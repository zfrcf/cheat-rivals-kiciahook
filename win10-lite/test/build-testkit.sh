#!/usr/bin/env bash
# Construit testkit.img : clé USB virtuelle FAT32 (étiquette TESTKIT) pour la VM de test.
# Contient un autounattend.xml 100 % automatique (efface le disque VIRTUEL, compte "Testeur"),
# TestPhase.ps1 et le mod-témoin Windhawk compilé. Ne JAMAIS utiliser ce fichier sur un vrai PC.
set -euo pipefail
KIT="$(cd "$(dirname "$0")/.." && pwd)"; WORK="$1"; T="$WORK/tmp/testkit"; rm -rf "$T"; mkdir -p "$T"
gen() {  # gen <uefi|bios> <sortie> : autounattend.xml du test pour ce mode d'amorçage
python3 -I - "$KIT/unattend/autounattend.xml" "$2" "$1" <<'PY'
import sys
s = open(sys.argv[1], encoding='utf-8').read()
mode = sys.argv[3]
s = s.replace('<Key>00000-00000-00000-00000-00000</Key><WillShowUI>Always</WillShowUI>',
              '<Key>VK7JG-NPHTM-C97JM-9MPGT-3V66T</Key><WillShowUI>OnError</WillShowUI>')  # clé générique d'installation Pro (publique, n'active pas)
if mode == 'bios':
    # BIOS hérité (carte ASUS M5A78L-M LX3) : disque MBR, « Réservé au système » actif + Windows
    parts = '''<CreatePartition wcm:action="add"><Order>1</Order><Type>Primary</Type><Size>500</Size></CreatePartition>
          <CreatePartition wcm:action="add"><Order>2</Order><Type>Primary</Type><Extend>true</Extend></CreatePartition>
        </CreatePartitions>
        <ModifyPartitions>
          <ModifyPartition wcm:action="add"><Order>1</Order><PartitionID>1</PartitionID><Format>NTFS</Format><Label>Réservé au système</Label><Active>true</Active></ModifyPartition>
          <ModifyPartition wcm:action="add"><Order>2</Order><PartitionID>2</PartitionID><Format>NTFS</Format><Label>Windows</Label><Letter>C</Letter></ModifyPartition>'''
    winpart = 2
else:
    # UEFI : disque GPT, partition EFI + MSR + Windows
    parts = '''<CreatePartition wcm:action="add"><Order>1</Order><Type>EFI</Type><Size>300</Size></CreatePartition>
          <CreatePartition wcm:action="add"><Order>2</Order><Type>MSR</Type><Size>16</Size></CreatePartition>
          <CreatePartition wcm:action="add"><Order>3</Order><Type>Primary</Type><Extend>true</Extend></CreatePartition>
        </CreatePartitions>
        <ModifyPartitions>
          <ModifyPartition wcm:action="add"><Order>1</Order><PartitionID>1</PartitionID><Format>FAT32</Format><Label>EFI</Label></ModifyPartition>
          <ModifyPartition wcm:action="add"><Order>2</Order><PartitionID>3</PartitionID><Format>NTFS</Format><Label>Windows</Label><Letter>C</Letter></ModifyPartition>'''
    winpart = 3
s = s.replace('<!--W10L:PE-EXTRA-->', '''<DiskConfiguration><Disk wcm:action="add"><DiskID>0</DiskID><WillWipeDisk>true</WillWipeDisk>
        <CreatePartitions>
          ''' + parts + '''
        </ModifyPartitions></Disk></DiskConfiguration>
      <ImageInstall><OSImage><InstallTo><DiskID>0</DiskID><PartitionID>%d</PartitionID></InstallTo>
        <InstallFrom><MetaData wcm:action="add"><Key>/IMAGE/INDEX</Key><Value>3</Value></MetaData></InstallFrom></OSImage></ImageInstall>''' % winpart)
s = s.replace('<ProtectYourPC>3</ProtectYourPC>', '<ProtectYourPC>3</ProtectYourPC><HideLocalAccountScreen>true</HideLocalAccountScreen><HideWirelessSetupInOOBE>true</HideWirelessSetupInOOBE>')
s = s.replace('<!--W10L:OOBE-EXTRA-->', '''<UserAccounts><LocalAccounts><LocalAccount wcm:action="add"><Name>Testeur</Name><Group>Administrators</Group>
        <Password><Value>Test1234!</Value><PlainText>true</PlainText></Password></LocalAccount></LocalAccounts></UserAccounts>
      <AutoLogon><Username>Testeur</Username><Enabled>true</Enabled><LogonCount>5</LogonCount>
        <Password><Value>Test1234!</Value><PlainText>true</PlainText></Password></AutoLogon>''')
s = s.replace('<!--W10L:FIRSTLOGON-EXTRA-->', '''<SynchronousCommand wcm:action="add"><Order>3</Order>
          <CommandLine>cmd.exe /c for %d in (A B D E F G H I J K L) do @if exist %d:\\TestPhase.ps1 start "" powershell.exe -NoProfile -ExecutionPolicy Bypass -WindowStyle Minimized -File %d:\\TestPhase.ps1 -Phase 1</CommandLine>
          <Description>Test VM phase 1</Description></SynchronousCommand>''')
assert s.count('W10L:') == 0
open(sys.argv[2], 'w', encoding='utf-8').write(s)
PY
python3 -I -c "import xml.dom.minidom,sys; xml.dom.minidom.parse(sys.argv[1])" "$2"
}
gen uefi "$T/autounattend.xml"
gen bios "$WORK/tmp/autounattend-bios.xml"
cp "$KIT/test/TestPhase.ps1" "$T/"
cp "$WORK/downloads/w10lite-selftest_1.0_424242.dll" "$T/" 2>/dev/null || cp /home/user/w10build/payload/w10lite-selftest_1.0_424242.dll "$T/"
IMG="$WORK/out/testkit.img"; rm -f "$IMG"
mkfs.fat -C -F 32 -n TESTKIT "$IMG" 65536 >/dev/null
mcopy -i "$IMG" "$T"/* ::/
mdir -i "$IMG" ::/
# Variante disquette 1,44 Mo (lue par Windows Setup comme support amovible A:)
FLP="$WORK/out/testkit.flp"; rm -f "$FLP"; mkfs.fat -C -n TESTKIT "$FLP" 1440 >/dev/null; mcopy -i "$FLP" "$T"/* ::/
# Variante BIOS hérité + disque MBR (même contenu, table de partitions MBR) : vm.sh avec VM_FW=bios
FLPB="$WORK/out/testkit-bios.flp"; rm -f "$FLPB"; mkfs.fat -C -n TESTKIT "$FLPB" 1440 >/dev/null
mcopy -i "$FLPB" "$T"/* ::/; mcopy -o -i "$FLPB" "$WORK/tmp/autounattend-bios.xml" ::/autounattend.xml
