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
    
    // Global Scanner para sa buong system
    private static final Scanner sc = new Scanner(System.in);

    public static void main(String[] args) {
        
        db = new config();
        
        if (config.connectDB() == null) { 
             System.out.println("System cannot start without a database connection.");
             sc.close();
             return;
        }

        guestManager = new GuestManager(db);
        roomManager = new RoomManager(db);
        userManager = new UserManager(db);
        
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
                System.out.println(" Invalid input. Please enter a number.");
                sc.nextLine();  
                continue;
            }
            sc.nextLine(); 

            if (choice == 1) {
                userManager.handleRegistration(sc);

            } else if (choice == 2) {
                // Returns: {role, userStatus, userId, uname}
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
                        
                        System.out.println(" Login Successful! Welcome, " + loginInfo[3] + " (" + role + ").");
                        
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
                           System.out.println(" Your account is pending approval by an admin.");
                    }
                    
                    // Reset user info upon logout/return
                    if (currentLoggedInUserId != -1) { 
                        currentLoggedInUserId = -1; 
                        currentLoggedInGuestId = -1; 
                        currentLoggedInUserType = null;
                    }
                }


            } else if (choice == 3) {
                System.out.println("✅ Exiting program... Goodbye!");
                break;

            } else {
                System.out.println(" Invalid choice. Please try again.");
            }
        }

        sc.close();
    }
    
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
                System.out.println("Invalid input. Please enter a number.");
                sc.nextLine();
                continue;
            }

            if (choice == 1) {
                userManager.approveUser(sc, true);
            } else if (choice == 2) {
                System.out.println("Logging out...");
                return;
            } else {
                System.out.println(" Invalid choice. Please try again.");
            }
        }
    }


    public static void adminMenu(Scanner sc) {
        while (true) {
            System.out.println("\n===== ADMIN MENU (MANAGEMENT) =====");
            System.out.println("1. Manage Rooms");
            System.out.println("2. Manage Users (Update/Delete/View)");
            System.out.println("3. Generate Booking Report");
            System.out.println("4. Logout");
            System.out.print("Enter choice: ");
            
            int choice;
            try {
                choice = sc.nextInt();
                sc.nextLine();
            } catch (java.util.InputMismatchException e) {
                System.out.println(" Invalid input. Please enter a number.");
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
                    System.out.println(" Invalid choice. Please try again.");
            }
        }
    }

    public static void staffMenu(Scanner sc) {
        while(true) {
            System.out.println("\n===== STAFF MENU =====");
            System.out.println("1. View All Rooms");
            System.out.println("2. Book Room for Guest (Using Guest ID)");
            System.out.println("3. Check-in Guest"); 
            System.out.println("4. Check-out Guest");
            System.out.println("5. Cancel Confirmed Booking");
            System.out.println("6. Generate Payment Receipt");
            System.out.println("7. Logout");
            System.out.print("Enter choice: ");
            
            int choice;
            try {
                choice = sc.nextInt();
                sc.nextLine();
            } catch (java.util.InputMismatchException e) {
                System.out.println(" Invalid input. Please enter a number.");
                sc.nextLine();
                continue;
            }
            
            switch (choice) {
                case 1:
                    roomManager.viewRooms();
                    break;
                case 2:
                    roomManager.viewAvailableRooms(); // Display available rooms first
                    guestManager.bookRoom(sc, true, -1); 
                    break;
                case 3:
                    guestManager.checkInGuest(sc); 
                    break;
                case 4:
                    guestManager.checkoutProcess(sc); 
                    break;
                case 5:
                    guestManager.cancelBooking(sc); // Ang FIXED method call
                    break;
                case 6:
                    guestManager.generatePaymentReceipt(sc); 
                    break;
                case 7:
                    System.out.println("Logging out...");
                    return;
                default:
                    System.out.println("Invalid choice.");
            }
        }
    }

    public static void guestMenu(Scanner sc) {
        while(true) {
            System.out.println("\n===== GUEST MENU =====");
            System.out.println("1. View Available Rooms");
            System.out.println("2. Book A Room (Online)"); 
            System.out.println("3. View My Bookings");
            System.out.println("4. Logout");
            System.out.print("Enter choice: ");
            
            int choice;
            try {
                choice = sc.nextInt();
                sc.nextLine();
            } catch (java.util.InputMismatchException e) {
                System.out.println(" Invalid input. Please enter a number.");
                sc.nextLine();
                continue;
            }
            
            switch (choice) {
                case 1:
                    roomManager.viewAvailableRooms();
                    break;
                case 2:
                    roomManager.viewAvailableRooms(); // Display available rooms first
                    guestManager.bookRoom(sc, false, currentLoggedInGuestId); 
                    break;
                case 3:
                    guestManager.viewMyBookings(currentLoggedInGuestId);
                    break;
                case 4:
                    System.out.println("Logging out...");
                    return;
                default:
                    System.out.println(" Invalid choice.");
            }
        }
    }
}