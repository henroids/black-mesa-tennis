# The owner's PC as the place his own Android apps get updates from and send logs to,
# over the Wi-Fi at home. One window for all of his projects; every project carries the
# same copy of this file. It runs in Windows, because Ubuntu under WSL can't be reached
# from outside. The projects' build scripts put it in Downloads\App updates, next to one
# folder per project with app.apk and update.json, and start it.
#
# Port 28654, only while the window is open. All it does:
#   UDP "update? <project>"             answers with the project's update.json, or {}
#   TCP "get <project>\n"               sends the project's app.apk
#   TCP "log <project> <name>.zip\n"    saves what follows in the project's logs folder
#                                       and answers "ok\n"
# The app checks its download against update.json, and Android checks the signature.
$ErrorActionPreference = 'Stop'
$rule = 'App updates at home'
if (-not (Get-NetFirewallRule -DisplayName $rule -ErrorAction SilentlyContinue)) {
    Write-Host 'First time: Windows asks for permission, so that your devices can reach this PC.'
    Write-Host 'It opens one port (28654), only for devices in your own network.'
    $add = "foreach (`$p in 'TCP', 'UDP') { New-NetFirewallRule -DisplayName '$rule' " +
        "-Direction Inbound -Action Allow -Protocol `$p -LocalPort 28654 -RemoteAddress LocalSubnet }"
    $code = [Convert]::ToBase64String([Text.Encoding]::Unicode.GetBytes($add))
    try {
        Start-Process powershell -Verb RunAs -Wait -ArgumentList '-NoProfile', '-EncodedCommand', $code
    } catch {
        Write-Host 'Without the permission your devices may not find this PC.'
    }
}
# C# 5, which is what the PowerShell that comes with Windows can compile.
Add-Type -TypeDefinition @'
using System;
using System.IO;
using System.Net;
using System.Net.Sockets;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading;

public static class HomeShare {
    const int Port = 28654;
    const long MostBytes = 200L << 20;
    static string root;

    public static void Run(string folder) {
        root = folder;
        TcpListener server = new TcpListener(IPAddress.Any, Port);
        UdpClient questions;
        try {
            server.Start();
            questions = new UdpClient(Port);
        } catch (SocketException) {
            Console.WriteLine("Another window is doing this already. You can close this one.");
            return;
        }
        Thread accept = new Thread(delegate() { Accept(server); });
        accept.IsBackground = true;
        accept.Start();
        Console.WriteLine("Your devices can get updates and send logs now, while this window is open.");
        while (true) {
            try {
                IPEndPoint device = new IPEndPoint(IPAddress.Any, 0);
                string question = Encoding.ASCII.GetString(questions.Receive(ref device));
                if (!question.StartsWith("update? ")) {
                    continue;
                }
                string project = Project(question.Substring(8));
                if (project == null) {
                    continue;
                }
                string info = Path.Combine(project, "update.json");
                byte[] answer = File.Exists(info) ? File.ReadAllBytes(info) : Encoding.ASCII.GetBytes("{}");
                questions.Send(answer, answer.Length, device);
            } catch (SocketException) {
                // A device that is gone again.
            } catch (IOException e) {
                Console.WriteLine(e.Message);
            }
        }
    }

    // The folder of a project, or null when there is none of that name.
    static string Project(string name) {
        string folder = Path.Combine(root, Regex.IsMatch(name, @"\A[a-z0-9-]{1,40}\z") ? name : "none");
        return Directory.Exists(folder) ? folder : null;
    }

    static void Accept(TcpListener server) {
        while (true) {
            TcpClient client = server.AcceptTcpClient();
            ThreadPool.QueueUserWorkItem(delegate {
                try {
                    client.SendTimeout = 30000;
                    client.ReceiveTimeout = 30000;
                    using (client) {
                        Serve(client.GetStream());
                    }
                } catch (IOException) {
                    Console.WriteLine("A device broke off");
                } catch (UnauthorizedAccessException e) {
                    Console.WriteLine(e.Message);
                }
            });
        }
    }

    static void Serve(NetworkStream device) {
        StringBuilder line = new StringBuilder();
        for (int c; (c = device.ReadByte()) != '\n'; ) {
            if (c < 0 || line.Length > 200) {
                return;
            }
            line.Append((char) c);
        }
        string[] words = line.ToString().Split(' ');
        string project = words.Length > 1 ? Project(words[1]) : null;
        if (project == null) {
            return;
        }
        if (words[0] == "get" && words.Length == 2) {
            using (FileStream app = new FileStream(Path.Combine(project, "app.apk"), FileMode.Open,
                    FileAccess.Read, FileShare.ReadWrite | FileShare.Delete)) {
                app.CopyTo(device);
            }
            Console.WriteLine(words[1] + ": update sent");
        } else if (words[0] == "log" && words.Length == 3
                && Regex.IsMatch(words[2], @"\A[A-Za-z0-9][A-Za-z0-9._-]{0,120}\.zip\z")) {
            SaveLog(device, Directory.CreateDirectory(Path.Combine(project, "logs")).FullName, words[2]);
            Console.WriteLine(words[1] + ": log " + words[2]);
        }
    }

    static void SaveLog(NetworkStream device, string folder, string name) {
        string part = Path.Combine(folder, Guid.NewGuid().ToString("N") + ".part");
        try {
            using (FileStream file = new FileStream(part, FileMode.CreateNew)) {
                byte[] buffer = new byte[65536];
                for (int count; (count = device.Read(buffer, 0, buffer.Length)) > 0; ) {
                    if (file.Length + count > MostBytes) {
                        throw new IOException("The log is too big");
                    }
                    file.Write(buffer, 0, count);
                }
            }
            string log = Path.Combine(folder, name);
            File.Delete(log);
            File.Move(part, log);
        } finally {
            File.Delete(part);
        }
        device.Write(Encoding.ASCII.GetBytes("ok\n"), 0, 3);
    }
}
'@
[HomeShare]::Run($PSScriptRoot)
