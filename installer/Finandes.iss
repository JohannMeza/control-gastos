; Script de instalador Windows para Finandes (SGFP-JAVA)
; Compilar con Inno Setup Compiler (https://jrsoftware.org/isinfo.php)

#define MyAppName "Finandes"
#define MyAppVersion "1.0.0"
#define MyAppPublisher "Johann Meza - UTP"
#define MyAppJar "ControlGastos.jar"

[Setup]
AppId={{8F4E2B10-6C9A-4D3E-9A12-4F5E6D7C8B9A}
AppName={#MyAppName}
AppVersion={#MyAppVersion}
AppPublisher={#MyAppPublisher}
DefaultDirName={localappdata}\{#MyAppName}
DefaultGroupName={#MyAppName}
AllowNoIcons=yes
PrivilegesRequired=lowest
OutputDir=..\dist
OutputBaseFilename=Finandes-Setup-{#MyAppVersion}
Compression=lzma
SolidCompression=yes
WizardStyle=modern

[Languages]
Name: "spanish"; MessagesFile: "compiler:Languages\Spanish.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"

[Files]
Source: "..\dist\{#MyAppJar}"; DestDir: "{app}"; Flags: ignoreversion
Source: "..\dist\lib\*"; DestDir: "{app}\lib"; Flags: ignoreversion recursesubdirs createallsubdirs
#if FileExists("..\config\db.azure.properties")
Source: "..\config\db.azure.properties"; DestDir: "{app}"; DestName: "db.properties"; Flags: onlyifdoesntexist
#else
Source: "..\config\db.properties.example"; DestDir: "{app}"; DestName: "db.properties"; Flags: onlyifdoesntexist
#endif

[Icons]
Name: "{group}\{#MyAppName}"; Filename: "javaw.exe"; Parameters: "-jar ""{app}\{#MyAppJar}"""; WorkingDir: "{app}"
Name: "{autodesktop}\{#MyAppName}"; Filename: "javaw.exe"; Parameters: "-jar ""{app}\{#MyAppJar}"""; WorkingDir: "{app}"; Tasks: desktopicon
Name: "{group}\Desinstalar {#MyAppName}"; Filename: "{uninstallexe}"

[Run]
Filename: "javaw.exe"; Parameters: "-jar ""{app}\{#MyAppJar}"""; WorkingDir: "{app}"; Description: "Ejecutar {#MyAppName}"; Flags: nowait postinstall skipifsilent
