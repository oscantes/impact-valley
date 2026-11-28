import java.util.Arrays;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/** One-shot Android source compiler using the installed JDK's Java Compiler API. */
public final class AndroidJavaCompile {
    private AndroidJavaCompile() { }

    public static void main(String[] args) {
        if (args.length < 3) {
            System.err.println("Usage: AndroidJavaCompile <android.jar> <classes> <source...>");
            System.exit(2);
        }
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            System.err.println("A full JDK is required to compile Android sources.");
            System.exit(2);
        }
        StandardJavaFileManager files = compiler.getStandardFileManager(null, null, null);
        Iterable<? extends JavaFileObject> sources = files.getJavaFileObjectsFromStrings(
                Arrays.asList(args).subList(2, args.length));
        boolean success = Boolean.TRUE.equals(compiler.getTask(
                null, files, null,
                Arrays.asList("-encoding", "UTF-8", "-source", "8", "-target", "8",
                        "-Xlint:-options", "-classpath", args[0], "-d", args[1]),
                null, sources).call());
        // This one-shot process exits here. On the installed Windows JDKs,
        // closing StandardJavaFileManager after a valid Android compile makes
        // ZipFS print an AccessDeniedException even though compilation passed.
        // Process exit releases its handles without that misleading diagnostic.
        System.exit(success ? 0 : 1);
    }
}
