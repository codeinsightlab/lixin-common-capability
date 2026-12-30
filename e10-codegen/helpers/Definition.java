import com.lixin.capability.digiwin.e10.annotation.Schema;
import java.lang.annotation.Annotation;
import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.util.StringJoiner;

/** Reads annotation values without initializing the business class. */
@Schema.Field(area="", path="", type="", label="")
public final class Definition {
    private static String json(Object value) throws ReflectiveOperationException {
        if (value instanceof Annotation) {
            Annotation annotation = (Annotation) value;
            StringJoiner result = new StringJoiner(",", "{", "}");
            for (Method property : annotation.annotationType().getDeclaredMethods()) {
                result.add(json(property.getName()) + ":" + json(property.invoke(annotation)));
            }
            return result.toString();
        }
        if (value.getClass().isArray()) {
            StringJoiner result = new StringJoiner(",", "[", "]");
            for (int i = 0; i < Array.getLength(value); i++) result.add(json(Array.get(value, i)));
            return result.toString();
        }
        if (value instanceof String) {
            StringBuilder result = new StringBuilder("\"");
            for (char c : value.toString().toCharArray()) {
                if (c < 32 || c == '"' || c == '\\') result.append(String.format("\\u%04x", (int)c));
                else result.append(c);
            }
            return result.append('"').toString();
        }
        return value.toString();
    }

    public static void main(String[] args) throws ReflectiveOperationException {
        Schema.Document doc = Class.forName(args[0], false, Definition.class.getClassLoader())
                .getAnnotation(Schema.Document.class);
        if (doc == null) throw new IllegalArgumentException("Missing @Document");
        // Use the installed SDK's defaults, including nested Picker defaults.
        System.out.println(json(doc));
        System.out.println(json(Definition.class.getAnnotation(Schema.Field.class)));
    }
}
