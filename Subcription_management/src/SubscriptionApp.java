import java.sql.*;
import java.time.LocalDate;
import java.util.Scanner;

public class SubscriptionApp {
    static final String URL = "jdbc:mysql://localhost:3306/subs_db";
    static final String USER = "root";
    static final String PASS = "";
    static Scanner sc = new Scanner(System.in);

    public static void main(String[] args) {
        try (Connection conn = DriverManager.getConnection(URL, USER, PASS)) {
            while (true) {
                System.out.println("\n=== Subscription Manager ===");
                System.out.println("1. Add Plan");
                System.out.println("2. Add Member");
                System.out.println("3. Subscribe Member to Plan");
                System.out.println("4. Renew Subscription");
                System.out.println("5. Cancel Subscription");
                System.out.println("6. View Active Subscriptions");
                System.out.println("7. List Plans");
                System.out.println("8. List Members");
                System.out.println("9. Exit");
                System.out.print("Choose: ");
                int ch = Integer.parseInt(sc.nextLine().trim());
                switch (ch) {
                    case 1: addPlan(conn); break;
                    case 2: addMember(conn); break;
                    case 3: subscribeMember(conn); break;
                    case 4: renewSubscription(conn); break;
                    case 5: cancelSubscription(conn); break;
                    case 6: viewActive(conn); break;
                    case 7: listPlans(conn); break;
                    case 8: listMembers(conn); break;
                    case 9: System.out.println("Bye"); return;
                    default: System.out.println("Invalid");
                }
            }
        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    static void addPlan(Connection conn) throws SQLException {
        System.out.print("Plan name: ");
        String name = sc.nextLine().trim();
        System.out.print("Price: ");
        double price = Double.parseDouble(sc.nextLine().trim());
        System.out.print("Duration days: ");
        int d = Integer.parseInt(sc.nextLine().trim());
        String sql = "INSERT INTO plans(name, price, duration_days) VALUES(?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setDouble(2, price);
            ps.setInt(3, d);
            ps.executeUpdate();
            System.out.println("Plan added.");
        }
    }

    static void addMember(Connection conn) throws SQLException {
        System.out.print("Member code (unique): ");
        String code = sc.nextLine().trim();
        System.out.print("Name: ");
        String name = sc.nextLine().trim();
        System.out.print("Phone: ");
        String phone = sc.nextLine().trim();
        System.out.print("Email: ");
        String email = sc.nextLine().trim();
        String sql = "INSERT INTO members(member_code, name, phone, email) VALUES(?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, code);
            ps.setString(2, name);
            ps.setString(3, phone.isEmpty()?null:phone);
            ps.setString(4, email.isEmpty()?null:email);
            ps.executeUpdate();
            System.out.println("Member added.");
        } catch (SQLIntegrityConstraintViolationException ex) {
            System.out.println("Member code already exists.");
        }
    }

    static void subscribeMember(Connection conn) throws SQLException {
        System.out.print("Member code: ");
        String code = sc.nextLine().trim();
        int memberId = findMemberId(conn, code);
        if (memberId == -1) { System.out.println("Member not found."); return; }

        listPlans(conn);
        System.out.print("Choose plan id: ");
        int planId = Integer.parseInt(sc.nextLine().trim());
        int dur = getPlanDuration(conn, planId);
        if (dur == -1) { System.out.println("Plan not found."); return; }

        LocalDate start = LocalDate.now();
        LocalDate end = start.plusDays(dur);

        String sql = "INSERT INTO subscriptions(member_id, plan_id, start_date, end_date, active) VALUES(?,?,?,?,1)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, memberId);
            ps.setInt(2, planId);
            ps.setDate(3, Date.valueOf(start));
            ps.setDate(4, Date.valueOf(end));
            ps.executeUpdate();
            System.out.println("Subscribed from " + start + " to " + end);
        }
    }

    static int findMemberId(Connection conn, String code) throws SQLException {
        String sql = "SELECT id FROM members WHERE member_code = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt("id");
                return -1;
            }
        }
    }

    static int getPlanDuration(Connection conn, int planId) throws SQLException {
        String sql = "SELECT duration_days FROM plans WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, planId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt("duration_days");
                return -1;
            }
        }
    }

    static void renewSubscription(Connection conn) throws SQLException {
        System.out.print("Subscription id to renew: ");
        int sid = Integer.parseInt(sc.nextLine().trim());
        // get current end_date and plan duration
        String q = "SELECT end_date, plan_id FROM subscriptions WHERE id = ? AND active = 1";
        try (PreparedStatement ps = conn.prepareStatement(q)) {
            ps.setInt(1, sid);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) { System.out.println("Active subscription not found."); return; }
                LocalDate end = rs.getDate("end_date").toLocalDate();
                int planId = rs.getInt("plan_id");
                int dur = getPlanDuration(conn, planId);
                LocalDate newEnd = end.plusDays(dur);
                String upd = "UPDATE subscriptions SET end_date = ? WHERE id = ?";
                try (PreparedStatement ps2 = conn.prepareStatement(upd)) {
                    ps2.setDate(1, Date.valueOf(newEnd));
                    ps2.setInt(2, sid);
                    ps2.executeUpdate();
                    System.out.println("Renewed. New end date: " + newEnd);
                }
            }
        }
    }

    static void cancelSubscription(Connection conn) throws SQLException {
        System.out.print("Subscription id to cancel: ");
        int sid = Integer.parseInt(sc.nextLine().trim());
        String upd = "UPDATE subscriptions SET active = 0 WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(upd)) {
            ps.setInt(1, sid);
            int u = ps.executeUpdate();
            if (u > 0) System.out.println("Cancelled.");
            else System.out.println("Subscription not found.");
        }
    }

    static void viewActive(Connection conn) throws SQLException {
        String sql = "SELECT s.id, m.member_code, m.name, p.name as plan_name, s.start_date, s.end_date " +
                     "FROM subscriptions s JOIN members m ON s.member_id=m.id " +
                     "JOIN plans p ON s.plan_id = p.id WHERE s.active = 1 ORDER BY s.end_date";
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            System.out.println("\nActive Subscriptions:");
            while (rs.next()) {
                System.out.printf("SubID:%d Member:%s (%s) Plan:%s From:%s To:%s\n",
                    rs.getInt("id"),
                    rs.getString("member_code"),
                    rs.getString("name"),
                    rs.getString("plan_name"),
                    rs.getDate("start_date"),
                    rs.getDate("end_date"));
            }
        }
    }

    static void listPlans(Connection conn) throws SQLException {
        String sql = "SELECT id, name, price, duration_days FROM plans";
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            System.out.println("\nPlans:");
            while (rs.next()) {
                System.out.printf("%d) %s - Rs.%.2f (%d days)\n",
                    rs.getInt("id"), rs.getString("name"), rs.getDouble("price"), rs.getInt("duration_days"));
            }
        }
    }

    static void listMembers(Connection conn) throws SQLException {
        String sql = "SELECT id, member_code, name, phone, email FROM members";
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            System.out.println("\nMembers:");
            while (rs.next()) {
                System.out.printf("%d) %s - %s (%s, %s)\n",
                    rs.getInt("id"),
                    rs.getString("member_code"),
                    rs.getString("name"),
                    rs.getString("phone")==null?"-":rs.getString("phone"),
                    rs.getString("email")==null?"-":rs.getString("email"));
            }
        }
    }
}
