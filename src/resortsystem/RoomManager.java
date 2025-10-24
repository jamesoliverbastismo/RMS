package resortsystem;

import config.config;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Scanner;

public class RoomManager {
    private final config db;

    public RoomManager(config db) {
        this.db = db;
    }
    
    // -------------------------------------------------
    // ROOM MANAGEMENT MENU
    // -------------------------------------------------
    
    public void manageRooms(Scanner sc) {
        while (true) {
            System.out.println("\n--- Room Management ---");
            System.out.println("1. Add Room");
            System.out.println("2. View All Rooms");
            System.out.println("3. Back to Admin Menu");
            System.out.print("Enter choice: ");
            int roomChoice;
            try {
                roomChoice = sc.nextInt();
                sc.nextLine(); 
            } catch (java.util.InputMismatchException e) {
                System.out.println("❌ Invalid input. Please enter a number.");
                sc.nextLine(); 
                continue;
            }

            if (roomChoice == 1) {
                addRoom(sc);
            } else if (roomChoice == 2) {
                viewRooms();
            } else if (roomChoice == 3) {
                return; 
            } else {
                System.out.println("❌ Invalid choice.");
            }
        }
    }

    // -------------------------------------------------
    // ROOM CRUD/VIEW LOGIC
    // -------------------------------------------------

    public void addRoom(Scanner sc) {
        System.out.println("\n--- Add New Room ---");
        
        System.out.print("Enter Room Number: ");
        String roomNo = sc.nextLine();
        System.out.print("Enter Room Type: ");
        String roomType = sc.nextLine();
        System.out.print("Enter Rate Per Night: ");
        double rate;
        try {
            rate = sc.nextDouble();
            sc.nextLine(); 
        } catch (java.util.InputMismatchException e) {
            System.out.println("❌ Invalid input for Rate. Operation cancelled.");
            sc.nextLine();
            return;
        }
        
        System.out.print("Enter Status (available/booked/occupied/maintenance): ");
        String status = sc.nextLine();

        String sql = "INSERT INTO room_table (room_no, room_type, rate_per_night, status) VALUES (?, ?, ?, ?)";
        db.addRecord(sql, roomNo, roomType, rate, status);
        System.out.println("✅ Room added successfully.");
    }

    public void viewRooms() {
        System.out.println("\n--- View All Rooms ---");
        String sql = "SELECT * FROM room_table";
        String[] headers = {"Room ID", "Room No", "Type", "Rate", "Status"};
        String[] cols = {"room_id", "room_no", "room_type", "rate_per_night", "status"};
        db.viewRecords(sql, headers, cols);
    }
    
    public void viewAvailableRooms() {
        System.out.println("\n--- View Available Rooms ---");
        String sql = "SELECT * FROM room_table WHERE status = 'available'";
        String[] headers = {"Room ID", "Room No", "Type", "Rate", "Status"};
        String[] cols = {"room_id", "room_no", "room_type", "rate_per_night", "status"};
        db.viewRecords(sql, headers, cols);
    }
    
    // -------------------------------------------------
    // ROOM STATUS/RATE HELPERS
    // -------------------------------------------------

    public boolean isRoomAvailable(int roomId) {
        String sql = "SELECT status FROM room_table WHERE room_id = ?";
        try (PreparedStatement ps = config.connectDB().prepareStatement(sql)) { 
            ps.setInt(1, roomId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                String status = rs.getString("status");
                return status.equalsIgnoreCase("available");
            }
        } catch (SQLException e) {
            System.out.println("Error checking room status: " + e.getMessage());
        }
        return false;
    }
    
    public double getRoomRate(int roomId) {
        String sql = "SELECT rate_per_night FROM room_table WHERE room_id = ?";
        try (PreparedStatement ps = config.connectDB().prepareStatement(sql)) { 
            ps.setInt(1, roomId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getDouble("rate_per_night");
            }
        } catch (SQLException e) {
            System.out.println("Error retrieving room rate: " + e.getMessage());
        }
        return -1;
    }
    
    public void updateRoomStatus(int roomId, String newStatus) {
        String updateRoomSql = "UPDATE room_table SET status = ? WHERE room_id = ?";
        db.updateRecord(updateRoomSql, newStatus, roomId);
    }
}