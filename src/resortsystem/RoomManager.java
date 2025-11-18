package resortsystem;

import config.config;
import java.util.Scanner;

public class RoomManager {
    private final config config;

    public RoomManager(config config) {
        this.config = config;
    }

    // =======================================================
    // 1. View Available Rooms
    // =======================================================
    public void viewAvailableRooms() {
        System.out.println("\n--- Available Rooms ---");
        String sql = "SELECT room_id, room_no, room_type, rate_per_night, capacity FROM room_table WHERE status = 'available' ORDER BY room_id ASC";
        String[] headers = {"Room ID", "Room No", "Type", "Rate/Night", "Capacity"};
        String[] cols = {"room_id", "room_no", "room_type", "rate_per_night", "capacity"};
        
        config.viewRecords(sql, headers, cols);
    }
    
    // =======================================================
    // 2. View All Rooms
    // =======================================================
    public void viewRooms() {
        System.out.println("\n--- All Rooms (Status) ---");
        String sql = "SELECT room_id, room_no, room_type, rate_per_night, capacity, status FROM room_table ORDER BY room_id ASC";
        String[] headers = {"Room ID", "Room No", "Type", "Rate/Night", "Capacity", "Status"};
        String[] cols = {"room_id", "room_no", "room_type", "rate_per_night", "capacity", "status"};
        
        config.viewRecords(sql, headers, cols);
    }

    // =======================================================
    // 3. Manage Rooms Menu
    // =======================================================
    public void manageRooms(Scanner sc) {
        while (true) {
            System.out.println("\n--- Manage Rooms ---");
            System.out.println("1. View All Rooms");
            System.out.println("2. Add New Room");
            System.out.println("3. Update Room Details"); // <--- GAGANA NA
            System.out.println("4. Delete Room");        // <--- GAGANA NA
            System.out.println("5. Back to Admin Menu");
            System.out.print("Enter choice: ");

            int choice;
            try {
                choice = sc.nextInt();
            } catch (java.util.InputMismatchException e) {
                System.out.println("Invalid input. Please enter a number.");
                sc.nextLine();
                continue;
            }
            sc.nextLine(); 

            switch (choice) {
                case 1: viewRooms(); break;
                case 2: addRoom(sc); break;
                case 3: updateRoom(sc); break;
                case 4: deleteRoom(sc); break;
                case 5: return;
                default: System.out.println("Invalid choice. Please try again.");
            }
        }
    }
    
    // =======================================================
    // 4. Add Room Logic (Gumagamit ng executeCUD)
    // =======================================================
    private void addRoom(Scanner sc) {
        System.out.println("\n--- Add New Room ---");
        System.out.print("Enter Room Number: ");
        String roomNo = sc.nextLine();
        
        System.out.print("Enter Room Type (e.g., Single, Double, Family): ");
        String roomType = sc.nextLine();
        
        System.out.print("Enter Rate Per Night: ");
        double rate;
        try {
            rate = sc.nextDouble();
        } catch (java.util.InputMismatchException e) {
            System.out.println("Invalid rate format. Room addition cancelled.");
            sc.nextLine(); return;
        }
        sc.nextLine();
        
        System.out.print("Enter Room Capacity: ");
        int capacity;
        try {
            capacity = sc.nextInt();
        } catch (java.util.InputMismatchException e) {
            System.out.println("Invalid capacity format. Room addition cancelled.");
            sc.nextLine(); return;
        }
        sc.nextLine();
        
        String sql = "INSERT INTO room_table (room_no, room_type, rate_per_night, capacity, status) VALUES (?, ?, ?, ?, 'available')";
        
        if (config.executeCUD(sql, roomNo, roomType, rate, capacity)) {
            System.out.println("✅ Room " + roomNo + " added successfully!");
        } else {
            System.out.println("❌ Failed to add room. Check database constraints.");
        }
    }

   // =======================================================
    // 5. UPDATE Room Logic (UPDATED FIX)
    // =======================================================
    private void updateRoom(Scanner sc) {
        System.out.println("\n--- Update Room Details ---");
        viewRooms(); 

        System.out.print("Enter Room ID to Update (or 0 to cancel): ");
        int roomId;
        try {
            roomId = sc.nextInt();
        } catch (java.util.InputMismatchException e) {
            System.out.println("Invalid input. Update cancelled.");
            sc.nextLine(); return;
        }
        sc.nextLine();

        if (roomId <= 0) {
            System.out.println("Update cancelled.");
            return;
        }

        System.out.println("Enter NEW values (Leave blank to keep current value)");
        
        System.out.print("New Room Type: ");
        String newType = sc.nextLine();
        
        System.out.print("New Rate Per Night: ");
        String newRateStr = sc.nextLine();
        
        System.out.print("New Capacity: ");
        String newCapacityStr = sc.nextLine();

        System.out.print("New Status (available/Booked/maintenance): ");
        String newStatus = sc.nextLine();
        
        StringBuilder updateSql = new StringBuilder("UPDATE room_table SET ");
        
        // Dito ang FIX: Taasan ang array size sa 5 (4 fields + 1 ID)
        Object[] params = new Object[5]; 
        int paramCount = 0;
        
        // Dynamic construction ng query
        if (!newType.isEmpty()) {
            updateSql.append("room_type = ?, ");
            params[paramCount++] = newType;
        }
        if (!newRateStr.isEmpty()) {
            try {
                params[paramCount++] = Double.parseDouble(newRateStr);
                updateSql.append("rate_per_night = ?, ");
            } catch (NumberFormatException e) {
                System.out.println("Invalid rate format. Skipping rate update.");
            }
        }
        if (!newCapacityStr.isEmpty()) {
            try {
                params[paramCount++] = Integer.parseInt(newCapacityStr);
                updateSql.append("capacity = ?, ");
            } catch (NumberFormatException e) {
                System.out.println("Invalid capacity format. Skipping capacity update.");
            }
        }
        if (!newStatus.isEmpty()) {
            updateSql.append("status = ?, ");
            params[paramCount++] = newStatus;
        }
        
        // Check kung may updates
        if (paramCount == 0) {
            System.out.println("No changes detected. Update cancelled.");
            return;
        }

        // Tapusin ang SQL
        updateSql.delete(updateSql.length() - 2, updateSql.length()); 
        updateSql.append(" WHERE room_id = ?");
        
        // Idagdag ang Room ID. Ang paramCount ay 4 na dito kung lahat ay may laman.
        params[paramCount++] = roomId; 
        
        // Gawing tama ang array size (Ito ay kinakailangan dahil ang params ay Object[5] pero ang actual na ginamit ay mas maliit)
        Object[] finalParams = new Object[paramCount];
        System.arraycopy(params, 0, finalParams, 0, paramCount);


        if (config.executeCUD(updateSql.toString(), finalParams)) {
            System.out.println("✅ Room ID " + roomId + " updated successfully!");
        } else {
            System.out.println("❌ Update failed. Room ID not found or database error.");
        }
    }
    
    // =======================================================
    // 6. DELETE Room Logic (NEW IMPLEMENTATION)
    // =======================================================
    private void deleteRoom(Scanner sc) {
        System.out.println("\n--- Delete Room ---");
        viewRooms();

        System.out.print("Enter Room ID to Delete (or 0 to cancel): ");
        int roomId;
        try {
            roomId = sc.nextInt();
        } catch (java.util.InputMismatchException e) {
            System.out.println("Invalid input. Deletion cancelled.");
            sc.nextLine(); return;
        }
        sc.nextLine();

        if (roomId <= 0) {
            System.out.println("Deletion cancelled.");
            return;
        }

        // Check kung ginagamit pa ang room sa booking_table
        Object count = config.queryRecord("SELECT COUNT(*) FROM booking_table WHERE room_id = ? AND booking_status IN ('Confirmed', 'Checked In')", roomId);
        
        if (count instanceof Number && ((Number)count).intValue() > 0) {
             System.out.println("❌ Cannot delete Room ID " + roomId + ". It has " + count + " active booking(s).");
             return;
        }
        
        String sql = "DELETE FROM room_table WHERE room_id = ?";
        
        if (config.executeCUD(sql, roomId)) {
            System.out.println("✅ Room ID " + roomId + " deleted successfully!");
        } else {
            System.out.println("❌ Deletion failed. Room ID not found or database error.");
        }
    }
}