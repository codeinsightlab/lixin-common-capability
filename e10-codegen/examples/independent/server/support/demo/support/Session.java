package demo.support;

/** Host binds the authenticated principal and plant before serving a request. */
public final class Session {
    private static final ThreadLocal<Session> CURRENT = new ThreadLocal<>();
    private final String plant, user;
    public Session(String plant, String user) { this.plant=plant; this.user=user; }
    public void bind() { CURRENT.set(this); }
    public static void clear() { CURRENT.remove(); }
    public static String required() {
        Session s=CURRENT.get();
        if (s==null || s.plant==null || s.user==null) throw new IllegalStateException("No authenticated scope");
        return s.plant;
    }
    public static String erpPlantCode() { return required(); }
    public static String getUserId() { required(); return CURRENT.get().user; }
}
