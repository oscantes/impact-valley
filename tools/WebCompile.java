import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;
import org.teavm.tooling.ConsoleTeaVMToolLog;
import org.teavm.tooling.TeaVMTargetType;
import org.teavm.tooling.TeaVMTool;
import org.teavm.vm.TeaVMOptimizationLevel;

/** Compiles compiled Java bytecode into a browser JavaScript bundle via TeaVM. */
public final class WebCompile {
    private WebCompile() { }

    public static void main(String[] args) throws Exception {
        if (args.length < 4) {
            System.err.println("Usage: WebCompile <mainClass> <targetDir> <targetFile> <classpathEntry...>");
            System.exit(2);
        }
        String mainClass = args[0];
        File targetDir = new File(args[1]);
        String targetFile = args[2];
        List<File> classPath = new ArrayList<>();
        URL[] urls = new URL[args.length - 3];
        for (int i = 3; i < args.length; i++) {
            File f = new File(args[i]);
            classPath.add(f);
            urls[i - 3] = f.toURI().toURL();
        }

        try (URLClassLoader loader = new URLClassLoader(urls, WebCompile.class.getClassLoader())) {
            TeaVMTool tool = new TeaVMTool();
            tool.setTargetType(TeaVMTargetType.JAVASCRIPT);
            tool.setMainClass(mainClass);
            tool.setTargetDirectory(targetDir);
            tool.setTargetFileName(targetFile);
            tool.setClassLoader(loader);
            tool.setOptimizationLevel(TeaVMOptimizationLevel.ADVANCED);
            tool.setObfuscated(true);
            tool.setStrict(false);
            tool.setDebugInformationGenerated(false);
            tool.setSourceMapsFileGenerated(false);
            tool.setLog(new ConsoleTeaVMToolLog(false));
            tool.generate();

            if (!tool.getProblemProvider().getSevereProblems().isEmpty()) {
                System.err.println("TeaVM compilation reported severe problems.");
                System.exit(1);
            }
        }
    }
}
