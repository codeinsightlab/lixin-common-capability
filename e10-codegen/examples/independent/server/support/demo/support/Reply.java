package demo.support;
public final class Reply {
    public final Object data;
    private Reply(Object data) { this.data=data; }
    public static Reply success(Object data) { return new Reply(data); }
}
