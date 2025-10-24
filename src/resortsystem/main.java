package resortsystem;

import config.config;
import java.util.Scanner;
import java.sql.SQLException;

public class main {

    private static int currentLoggedInUserId = -1;
    private static int currentLoggedInGuestId = -1;
    private static String currentLoggedInUserType = null;

    private static config db;
    private static GuestManager guestManager;
    private static RoomManager roomManager;
    private static UserManager userManager;

    // -------------------------------------------------
    // MAIN METHOD (Entry Point)
    // -------------------------------------------------
    public static void main(String[] args) {
        
        db = new config();
        Scanner sc = new Scanner(System.in);
        
        // Check database connection
        if (config.connectDB() == null) { 
             System.out.println("System cannot start without a database connection.");
             sc.close();
             return;
        }

        // Initialize Managers
        guestManager = new GuestManager(db);
        roomManager = new RoomManager(db);
        userManager = new UserManager(db);
        
        // Setup initial user (FIXED: Uses separate check and add methods)
        if (userManager.requiresSuperAdminSetup()) {
             userManager.addSuperAdmin(sc);
        }

        while (true) {
            System.out.println("\n===== RESORT MANAGEMENT SYSTEM =====");
            System.out.println("1. Register");
            System.out.println("2. Login");
            System.out.println("3. Exit");
            System.out.print("Enter choice: ");

            int choice;
            try {
                choice = sc.nextInt();
            } catch (java.util.InputMismatchException e) {
                System.out.println("❌ Invalid input. Please enter a number.");
                sc.nextLine();  
                continue;
            }
            sc.nextLine(); 

            if (choice == 1) {
                userManager.handleRegistration(sc);

            } else if (choice == 2) {
                String[] loginInfo = userManager.handleLogin(sc);
                String role = loginInfo[0];
                String userStatus = loginInfo[1];
                
                if (role != null && userStatus != null) {
                    boolean isSuperAdmin = role.equalsIgnoreCase("super_admin");
                    boolean isApprovedAdminOrStaff = (role.equalsIgnoreCase("admin") || role.equalsIgnoreCase("staff")) && userStatus.equalsIgnoreCase("Approved");
                    boolean isApprovedGuest = role.equalsIgnoreCase("guest") && userStatus.equalsIgnoreCase("Approved");
                    
                    if (isSuperAdmin || isApprovedAdminOrStaff || isApprovedGuest) {
                        currentLoggedInUserId = Integer.parseInt(loginInfo[2]);
                        currentLoggedInUserType = role;
                        
                        if (role.equalsIgnoreCase("guest")) {
                            currentLoggedInGuestId = userManager.getGuestIdFromUserId(currentLoggedInUserId);
                        }
                        
                        System.out.println("✅ Login Successful! Welcome, " + loginInfo[3] + " (" + role + ").");
                        
                        switch (role.toLowerCase()) {
                            case "super_admin":
                                superAdminMenu(sc);
                                break;
                            case "admin":
                                adminMenu(sc);
                                break;
                            case "staff":
                                staffMenu(sc);
                                break;
                            case "guest":
                                guestMenu(sc);
                                break;
                        }
                    } else if (userStatus.equalsIgnoreCase("Pending")) {
                         System.out.println("⚠️ Your account is pending approval by an admin.");
                    }
                    
                    if (currentLoggedInUserId != -1) { // Reset on logout
                        currentLoggedInUserId = -1; 
                        currentLoggedInGuestId = -1; 
                        currentLoggedInUserType = null;
                    }
                }


            } else if (choice == 3) {
                System.out.println("👋 Exiting program... Goodbye!");
                break;

            } else {
                System.out.println("❌ Invalid choice. Please try again.");
            }
        }

        sc.close();
    }
    
    // -------------------------------------------------
    // ROLE MENUS (Delegating to Managers)
    // -------------------------------------------------
    
    public static void superAdminMenu(Scanner sc) {
        while (true) {
            System.out.println("\n===== SUPER ADMIN MENU (APPROVALS) =====");
            System.out.println("1. Approve User Accounts (Pending Users)");
            System.out.println("2. Logout");
            System.out.print("Enter choice: ");
            
            int choice;
            try {
                choice = sc.nextInt();
                sc.nextLine();
            } catch (java.util.InputMismatchException e) {
                System.out.println("❌ Invalid input. Please enter a number.");
                sc.nextLine();
                continue;
            }

            if (choice == 1) {
                userManager.approveUser(sc, true);
            } else if (choice == 2) {
                System.out.println("Logging out...");
                return;
            } else {
                System.out.println("❌ Invalid choice. Please try again.");
            }
        }
    }


    public static void adminMenu(Scanner sc) {
        while (true) {
            System.out.println("\n===== ADMIN MENU (MANAGEMENT) =====");
            System.out.println("1. Manage Rooms");
            System.out.println("2. Manage Users (Update/Delete)");
            System.out.println("3. Generate Booking Report");
            System.out.println("4. Logout");
            System.out.print("Enter choice: ");
            
            int choice;
            try {
                choice = sc.nextInt();
                sc.nextLine();
            } catch (java.util.InputMismatchException e) {
                System.out.println("❌ Invalid input. Please enter a number.");
                sc.nextLine();
                continue;
            }

            switch (choice) {
                case 1: 
                    roomManager.manageRooms(sc);
                    break;
                case 2: 
                    userManager.manageUsers(sc); 
                    break;
                case 3: 
                    guestManager.generateBookingReport();
                    break;
                case 4:
                    System.out.println("Logging out...");
                    return;
                default:
                    System.out.println("❌ Invalid choice. Please try again.");
            }
        }
    }

    public static void staffMenu(Scanner sc) {
        while(true) {
            System.out.println("\n===== STAFF MENU =====");
            System.out.println("1. View All Rooms");
            System.out.println("2. Book Room for Guest (Using Guest ID)");
            System.out.println("3. Check-in Guest"); 
            System.out.println("4. Check-out Guest / Generate Bill");
            System.out.println("5. Logout");
            System.out.print("Enter choice: ");
            
            int choice;
            try {
                choice = sc.nextInt();
                sc.nextLine();
            } catch (java.util.InputMismatchException e) {
                System.out.println("❌ Invalid input. Please enter a number.");
                sc.nextLine();
                continue;
            }
            
            if (choice == 1) {
                roomManager.viewRooms();
            } else if (choice == 2) {
                guestManager.bookRoom(sc, true, -1); // Staff booking (uses guest ID input)
            } else if (choice == 3) {
                guestManager.checkInGuest(sc); 
            } else if (choice == 4) {
                guestManager.checkoutProcess(sc); 
            } else if (choice == 5) {
                System.out.println("Logging out...");
                return;
            } else {
                System.out.println("❌ Invalid choice.");
            }
        }
    }

    public static void guestMenu(Scanner sc) {
        while(true) {
            System.out.println("\n===== GUEST MENU =====");
            System.out.println("1. View Available Rooms");
            System.out.println("2. Book A Room (Online)"); 
            System.out.println("3. Logout");
            System.out.print("Enter choice: ");
            
            int choice;
            try {
                choice = sc.nextInt();
                sc.nextLine();
            } catch (java.util.InputMismatchException e) {
                System.out.println("❌ Invalid input. Please enter a number.");
                sc.nextLine();
                continue;
            }
            
            if (choice == 1) {
                roomManager.viewAvailableRooms();
            } else if (choice == 2) {
                guestManager.bookRoom(sc, false, currentLoggedInGuestId); // Guest booking (uses currentLoggedInGuestId)
            } else if (choice == 3) {
                System.out.println("Logging out...");
                return;
            } else {
                System.out.println("❌ Invalid choice.");
            }
        }
    }
}