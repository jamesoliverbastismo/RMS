package resortsystem;

import config.config;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Scanner;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public class UserManager {
    private final config db;

    public UserManager(config db) {
        this.db = db;
    }

    private String hashPassword(String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(password.getBytes());
            byte[] bytes = md.digest();
            
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < bytes.length; i++) {
                sb.append(Integer.toString((bytes[i] & 0xff) + 0x100, 16).substring(1));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            System.out.println(" Hashing Error: SHA-256 not supported. " + e.getMessage());
            return null;
        }
    }
    
    private int getLatestAutoIncrementId(String tableName) {
        if (tableName.isEmpty() || !tableName.matches("[a-zA-Z0-9_]+")) {
            return -1;
        }
        // Assuming your database uses 'rowid' or an equivalent sequential ID
        String sql = "SELECT MAX(rowid) FROM " + tableName; 
        try (Connection conn = config.connectDB();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            System.out.println("Error retrieving latest ID: " + e.getMessage());
        }
        return -1;
    }

    
    public void handleRegistration(Scanner sc) {
        System.out.println("\n--- New User Registration ---");
        
        System.out.print("Enter Username: ");
        String uname = sc.nextLine();

        // --- VALIDATION LOOP for User Type ---
        String utype;
        while (true) {
            System.out.print("Enter User Type (guest/staff/admin): ");
            utype = sc.nextLine().toLowerCase();
            
            if (utype.equals("guest") || utype.equals("staff") || utype.equals("admin")) {
                break; // Exit loop if valid
            } else {
                System.out.println("❌ Invalid User Type. Please choose only 'guest', 'staff', or 'admin'.");
            }
        }
        // --- END VALIDATION LOOP ---
        
        System.out.print("Enter Password: ");
        String upass = sc.nextLine();
        
        String hashedPassword = hashPassword(upass);
        if (hashedPassword == null) {
            System.out.println(" Registration failed due to password hashing error.");
            return;
        }
        
        // Guest accounts are auto-approved, Staff/Admin accounts are Pending
        String status = (utype.equalsIgnoreCase("guest")) ? "Approved" : "Pending";
        
        String sql = "INSERT INTO user_table (username, user_type, password, status) VALUES (?, ?, ?, ?)";
        db.addRecord(sql, uname, utype, hashedPassword, status);
        System.out.println("User login account created. Status: " + status);
        
        if (utype.equalsIgnoreCase("guest")) {
            // Retrieve the ID of the newly created user record
            int newUserId = getLatestAutoIncrementId("user_table"); 
            if(newUserId != -1) {
                 registerGuestInfo(sc, newUserId);
            } else {
                 System.out.println(" Warning: Could not retrieve new User ID. Guest info may need manual linking.");
            }
        }
    }
    
    private void registerGuestInfo(Scanner sc, int userId) {
        System.out.println("\n--- Guest Information Record ---");
        
        System.out.print("Enter Full Name: ");
        String name = sc.nextLine();
        System.out.print("Enter Contact Number: ");
        String contact = sc.nextLine();
        
        String guestSql = "INSERT INTO guest_table (user_id, full_name, phone_number) VALUES (?, ?, ?)";
        db.addRecord(guestSql, userId, name, contact);
        System.out.println(" Guest personal record created in guest_table.");
    }
    
    public String[] handleLogin(Scanner sc) {
        System.out.println("\n--- User Login ---");
        System.out.print("Enter Username: ");
        String uname = sc.nextLine();

        System.out.print("Enter Password: ");
        String upass = sc.nextLine();
        
        String inputHashedPassword = hashPassword(upass);
        if (inputHashedPassword == null) {
            System.out.println(" Login failed due to password hashing error.");
            return new String[]{null, null, "-1", null};
        }

        String role = null;
        String userStatus = null;
        int userId = -1;
        
        String sql = "SELECT user_id, user_type, password, status FROM user_table WHERE username = ?";
        try (PreparedStatement ps = config.connectDB().prepareStatement(sql)) { 
            ps.setString(1, uname);
            
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                String storedHashedPassword = rs.getString("password");
                
                if (inputHashedPassword.equals(storedHashedPassword)) {
                    userId = rs.getInt("user_id");
                    role = rs.getString("user_type");
                    userStatus = rs.getString("status");
                } else {
                    System.out.println(" Invalid login credentials.");
                    return new String[]{null, null, "-1", null};
                }
            }
        } catch (SQLException e) {
            System.out.println(" Login error: " + e.getMessage());
        }
        
        if (role != null) {
            return new String[]{role, userStatus, String.valueOf(userId), uname};
        } else {
            System.out.println(" Invalid login credentials.");
            return new String[]{null, null, "-1", null};
        }
    }
    
    
    
   // Sa loob ng UserManager.java:
    public int getGuestIdFromUserId(int userId) {
        String sql = "SELECT guest_id FROM guest_table WHERE user_id = ?";
        Object result = db.queryRecord(sql, userId);

        if (result instanceof Number) {
            return ((Number) result).intValue();
        }
        return -1; // Babalik ng -1 kapag walang link
}
    
    
    public void manageUsers(Scanner sc) {
        while (true) {
            System.out.println("\n--- User Management ---");
            System.out.println("1. View All Users");
            System.out.println("2. Update User Account");
            System.out.println("3. Delete User Account");
            System.out.println("4. Back to Admin Menu");
            System.out.print("Enter choice: ");
            int userChoice;
            try {
                userChoice = sc.nextInt();
                sc.nextLine(); 
            } catch (java.util.InputMismatchException e) {
                System.out.println(" Invalid input. Please enter a number.");
                sc.nextLine(); 
                continue;
            }

            if (userChoice == 1) {
                viewUsers(false);
            } else if (userChoice == 2) {
                updateUser(sc);
            } else if (userChoice == 3) {
                deleteUser(sc);
            } else if (userChoice == 4) {
                return; 
            } else {
                System.out.println(" Invalid choice.");
            }
        }
    }
    
    public void viewUsers(boolean showPendingOnly) {
        String sql;
        if (showPendingOnly) {
            System.out.println("\n--- View PENDING Users ---");
            sql = "SELECT user_id, username, user_type, status FROM user_table WHERE status = 'Pending'"; 
        } else {
            System.out.println("\n--- View All Users ---");
            sql = "SELECT user_id, username, user_type, status FROM user_table"; 
        }
        
        String[] headers = {"ID", "Username", "Type", "Status"};
        String[] cols = {"user_id", "username", "user_type", "status"};
        db.viewRecords(sql, headers, cols);
    }
    
    public void approveUser(Scanner sc, boolean isSuperAdminApproval) {
        System.out.println("\n--- Approve User Account ---");
        viewUsers(true);
        
        System.out.print("Enter User ID to APPROVE: ");
        int uid;
        try {
            uid = sc.nextInt();
            sc.nextLine();
        } catch (java.util.InputMismatchException e) {
            System.out.println("Invalid input for ID. Operation cancelled.");
            sc.nextLine();
            return;
        }

        String sql = "UPDATE user_table SET status = ? WHERE user_id = ?";
        db.updateRecord(sql, "Approved", uid);
        System.out.println(" User ID " + uid + " has been Approved.");
    }
    
    private void updateUser(Scanner sc) {
        System.out.println("\n--- Update User Account ---");
        viewUsers(false);
        
        System.out.print("Enter User ID to Update: ");
        int uid;
        try {
            uid = sc.nextInt();
            sc.nextLine();
        } catch (java.util.InputMismatchException e) {
            System.out.println(" Invalid input for ID. Operation cancelled.");
            sc.nextLine();
            return;
        }

        System.out.print("Enter NEW User Type (guest/staff/admin/super_admin): ");
        String newType = sc.nextLine();
        System.out.print("Enter NEW Status (Pending/Approved): ");
        String newStatus = sc.nextLine();

        String sql = "UPDATE user_table SET user_type = ?, status = ? WHERE user_id = ?";
        db.updateRecord(sql, newType, newStatus, uid);
        System.out.println("User ID " + uid + " updated successfully.");
    }
    
    private void deleteUser(Scanner sc) {
        System.out.println("\n--- Delete User Account ---");
        viewUsers(false);
        
        System.out.print("Enter User ID to DELETE: ");
        int uid;
        try {
            uid = sc.nextInt();
            sc.nextLine();
        } catch (java.util.InputMismatchException e) {
            System.out.println(" Invalid input for ID. Operation cancelled.");
            sc.nextLine();
            return;
        }
        
        System.out.print("WARNING: Deleting User " + uid + " will also delete associated guest records. Confirm (Y/N): ");
        if (!sc.nextLine().equalsIgnoreCase("Y")) {
            System.out.println("Deletion cancelled.");
            return;
        }

        String deleteGuestSql = "DELETE FROM guest_table WHERE user_id = ?";
        db.deleteRecord(deleteGuestSql, uid);
        
        String deleteUserSql = "DELETE FROM user_table WHERE user_id = ?";
        db.deleteRecord(deleteUserSql, uid);
        System.out.println(" User ID " + uid + " and associated guest record deleted successfully.");
    }
    
    // -------------------------------------------------
    // INITIAL SETUP 
    // -------------------------------------------------
    
    public boolean requiresSuperAdminSetup() {
        String sql = "SELECT COUNT(*) FROM user_table WHERE user_type = 'super_admin'";
        try (PreparedStatement ps = config.connectDB().prepareStatement(sql); 
             ResultSet rs = ps.executeQuery()) {
            
            if (rs.next() && rs.getInt(1) == 0) {
                return true;
            }
        } catch (SQLException e) {
            System.out.println(" Error checking Super Admin existence: " + e.getMessage());
        }
        return false;
    }

    public void addSuperAdmin(Scanner sc) {
        System.out.println("\nNO SUPER ADMIN FOUND! Setting up initial Super Admin.");
        System.out.print("Enter Super Admin Username: ");
        String uname = sc.nextLine();
        System.out.print("Enter Super Admin Password: ");
        String upass = sc.nextLine();
        
        String hashedPassword = hashPassword(upass);
        if (hashedPassword == null) {
            System.out.println(" Super Admin setup failed due to password hashing error.");
            return;
        }
        
        String insertSql = "INSERT INTO user_table (username, user_type, password, status) VALUES (?, ?, ?, ?)";
        db.addRecord(insertSql, uname, "super_admin", hashedPassword, "Approved");
        System.out.println("Initial Super Admin created. Please proceed to login.");
    }
}