import java.util.Set;
import java.util.StringJoiner;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.*;
import javax.lang.model.util.ElementFilter;

/** Report resolved method declarations even when the candidate Service fails to compile. */
@SupportedAnnotationTypes("*")
public final class BusinessSignatures extends AbstractProcessor {
    @Override public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    @Override public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
        for (TypeElement type : ElementFilter.typesIn(round.getRootElements())) {
            if (!type.getSimpleName().toString().endsWith("Business")) continue;
            for (ExecutableElement method : ElementFilter.methodsIn(type.getEnclosedElements())) {
                StringJoiner parameters = new StringJoiner(", ", "(", ")");
                for (VariableElement p : method.getParameters()) parameters.add(p.asType().toString());
                StringBuilder signature = new StringBuilder();
                for (Modifier modifier : method.getModifiers()) {
                    if (modifier == Modifier.PUBLIC || modifier == Modifier.PRIVATE ||
                        modifier == Modifier.PROTECTED || modifier == Modifier.STATIC)
                        signature.append(modifier).append(' ');
                }
                signature.append(method.getReturnType()).append(' ').append(method.getSimpleName()).append(parameters);
                System.out.println(type.getQualifiedName() + "\t" + method.getSimpleName() + "\t" + signature);
            }
        }
        return false;
    }
}
