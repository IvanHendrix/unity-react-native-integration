using System;
using System.IO;
using System.Linq;
using UnityEditor;
using UnityEditor.Build.Reporting;
using UnityEngine;

public static class ExportAndroidLibrary
{
    // Batch entry point:
    // Unity.exe -batchmode -quit -projectPath <path> -executeMethod ExportAndroidLibrary.ExportBatch
    public static void ExportBatch()
    {
        string exportRoot = @"E:\Projects\AvatarUnity\Builds\AndroidExport";
        ExportTo(exportRoot);
    }

    [MenuItem("Build/Export Android Library")]
    public static void ExportFromMenu()
    {
        string exportRoot = EditorUtility.SaveFolderPanel("Export Android Project", "E:\\Projects\\AvatarUnity\\Builds", "AndroidExport");
        if (string.IsNullOrWhiteSpace(exportRoot))
            return;

        ExportTo(exportRoot);
    }

    private static void ExportTo(string exportRoot)
    {
        string[] scenes = EditorBuildSettings.scenes
            .Where(scene => scene.enabled)
            .Select(scene => scene.path)
            .ToArray();

        if (scenes.Length == 0)
            throw new Exception("No enabled scenes in Build Settings.");

        if (Directory.Exists(exportRoot))
            Directory.Delete(exportRoot, true);

        Directory.CreateDirectory(exportRoot);

        var buildOptions = new BuildPlayerOptions
        {
            scenes = scenes,
            locationPathName = exportRoot,
            target = BuildTarget.Android,
            options = BuildOptions.AcceptExternalModificationsToPlayer
        };

        BuildReport report = BuildPipeline.BuildPlayer(buildOptions);
        BuildSummary summary = report.summary;

        Debug.Log($"[ExportAndroidLibrary] Result={summary.result}, Errors={summary.totalErrors}, Output={exportRoot}");

        if (summary.result != BuildResult.Succeeded)
            throw new Exception($"Android export failed. Errors: {summary.totalErrors}");
    }
}

