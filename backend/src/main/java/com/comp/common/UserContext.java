package com.comp.common;

public class UserContext {
    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    public static void set(LoginUser u) { HOLDER.set(u); }
    public static LoginUser get() { return HOLDER.get(); }
    public static Long userId() { return HOLDER.get() == null ? null : HOLDER.get().userId; }
    public static String userType() { return HOLDER.get() == null ? null : HOLDER.get().userType; }
    public static boolean is(String... userTypes) {
        String current = userType();
        if (current == null) return false;
        for (String type : userTypes) {
            if (current.equals(type)) return true;
        }
        return false;
    }
    public static void clear() { HOLDER.remove(); }

    public record LoginUser(Long userId, String username, String realName,
                           String userType, Long collegeId, String ip,
                           boolean mustChangePassword) {
        public LoginUser(Long userId, String username, String realName,
                         String userType, Long collegeId) {
            this(userId, username, realName, userType, collegeId, null, false);
        }

        public LoginUser(Long userId, String username, String realName,
                         String userType, Long collegeId, String ip) {
            this(userId, username, realName, userType, collegeId, ip, false);
        }
    }
}
