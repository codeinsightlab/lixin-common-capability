import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lixin.capability.digiwin.e10.gateway.E10OapiOperation;
import com.lixin.capability.digiwin.e10.gateway.E10OapiType;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.util.List;

/** Offline, development-only. Read declarations without creating clients or running SDK code. */
public final class CatalogProbe {
    private static final ObjectMapper JSON = new ObjectMapper();

    private static void fields(ArrayNode rows, Class<?> owner, String prefix, boolean input)
            throws ReflectiveOperationException {
        if (!owner.getName().startsWith("com.lixin.capability.digiwin.e10.")) return;
        for (Field f : owner.getDeclaredFields()) {
            JsonProperty wire = f.getAnnotation(JsonProperty.class);
            if (wire == null) continue;
            String name = f.getName();
            String suffix = Character.toUpperCase(name.charAt(0)) + name.substring(1);
            if (!owner.getMethod("get" + suffix).getGenericReturnType().equals(f.getGenericType())
                    || (input && !owner.getMethod("set" + suffix, f.getType())
                    .getGenericParameterTypes()[0].equals(f.getGenericType()))) {
                throw new IllegalArgumentException("SDK accessor mismatch: " + f);
            }
            String path = prefix + wire.value();
            ObjectNode row = rows.addObject().put("owner", owner.getName()).put("path", path)
                    .put("alias", wire.value()).put("name", name);
            if (f.getType() == List.class) {
                Class<?> child = element(f.getGenericType());
                row.put("kind", "List<" + child.getSimpleName() + ">").put("child", child.getName());
                fields(rows, child, path + ".", input);
            } else {
                row.put("kind", f.getType().getSimpleName()).put("child", "");
            }
        }
    }

    private static Class<?> element(java.lang.reflect.Type type) {
        return (Class<?>) ((ParameterizedType) type).getActualTypeArguments()[0];
    }

    public static void main(String[] args) throws ReflectiveOperationException {
        Class<?> gateway = null;
        for (int i = 2; i < args.length; i++) {
            Class<?> candidate = Class.forName(args[i], false, CatalogProbe.class.getClassLoader());
            E10OapiType binding = candidate.getAnnotation(E10OapiType.class);
            if (binding == null || !binding.group().equals(args[0]) || !binding.type().equals(args[1])) continue;
            if (gateway != null) throw new IllegalArgumentException("Ambiguous SDK gateway: " + args[1]);
            gateway = candidate;
        }
        if (gateway == null) throw new IllegalArgumentException("Missing SDK gateway: " + args[1]);
        E10OapiType type = gateway.getAnnotation(E10OapiType.class);
        ObjectNode doc = JSON.createObjectNode().put("group", type.group()).put("type", type.type())
                .put("gateway", gateway.getName());
        ArrayNode methods = doc.putArray("operations");
        for (Method m : gateway.getDeclaredMethods()) {
            E10OapiOperation op = m.getAnnotation(E10OapiOperation.class);
            if (op == null || m.getParameterTypes()[0] == List.class) continue;
            if (!op.group().equals(type.group()) || !op.type().equals(type.type())) {
                throw new IllegalArgumentException("SDK operation owner mismatch: " + m);
            }
            Class<?> request = m.getParameterTypes()[0];
            Class<?> response = element(m.getGenericReturnType());
            ObjectNode row = methods.addObject().put("operation", op.operation()).put("method", m.getName())
                    .put("service", op.serviceName()).put("description", op.description())
                    .put("request", request.getName()).put("response", response.getName());
            // Query filters live in E10QueryRequest.builder(), never in the business fields.
            if (op.operation().equals("Query")) row.putArray("inputs");
            else fields(row.putArray("inputs"), request, "", true);
            fields(row.putArray("outputs"), response, "", false);
        }
        System.out.print(doc);
    }
}
