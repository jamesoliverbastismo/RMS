package resortsystem;

import config.config;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Scanner;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

public class GuestManager {
    private final config db;
    private final RoomManager roomManager; 

    public GuestManager(config db) {
        this.db = db;
        this.roomManager = new RoomManager(db); 
    }
    
    // -------------------------------------------------
    // BOOKING LOGIC
    // -------------------------------------------------
    
    public void bookRoom(Scanner sc, boolean isStaffBooking, int loggedInGuestId) {
        System.out.println("\n--- New Room Booking ---");
        
        int guestIdToBook;
        if (isStaffBooking) {
            System.out.print("Enter Guest ID (from guest_table) for this booking: ");
            try {
                guestIdToBook = sc.nextInt();
                sc.nextLine();
            } catch (java.util.InputMismatchException e) {
                System.out.println("❌ Invalid Guest ID. Booking cancelled.");
                sc.nextLine();
                return;
            }
        } else {
            if (loggedInGuestId == -1) {
                System.out.println("❌ Guest information not found. Cannot proceed with booking.");
                return;
            }
            guestIdToBook = loggedInGuestId;
        }
        
        roomManager.viewAvailableRooms();
        System.out.print("Enter Room ID to book: ");
        int roomId;
        try {
            roomId = sc.nextInt();
            sc.nextLine();
        } catch (java.util.InputMismatchException e) {
            System.out.println("❌ Invalid Room ID. Booking cancelled.");
            sc.nextLine();
            return;
        }
        
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        LocalDate checkInDate, checkOutDate;
        
        System.out.print("Enter Check-in Date (YYYY-MM-DD): ");
        String checkInStr = sc.nextLine();
        System.out.print("Enter Check-out Date (YYYY-MM-DD): ");
        String checkOutStr = sc.nextLine();
        
        try {
            checkInDate = LocalDate.parse(checkInStr, formatter);
            checkOutDate = LocalDate.parse(checkOutStr, formatter);
            
            if (checkOutDate.isBefore(checkInDate) || checkOutDate.isEqual(checkInDate)) {
                System.out.println("❌ Check-out date must be after Check-in date. Booking cancelled.");
                return;
            }
        } catch (java.time.format.DateTimeParseException e) {
            System.out.println("❌ Invalid date format. Please use YYYY-MM-DD. Booking cancelled.");
            return;
        }
        
        long nights = ChronoUnit.DAYS.between(checkInDate, checkOutDate);
        
        if (!roomManager.isRoomAvailable(roomId)) {
            System.out.println("❌ Room " + roomId + " is currently not available for booking. Booking cancelled.");
            return;
        }

        double rate = roomManager.getRoomRate(roomId);
        if (rate == -1) {
            System.out.println("❌ Error retrieving room rate. Booking cancelled.");
            return;
        }
        double totalPrice = rate * nights;
        
        String bookingSql = "INSERT INTO booking_table (guest_id, room_id, check_in_date, check_out_date, num_of_nights, total_price, booking_status) VALUES (?, ?, ?, ?, ?, ?, ?)";
        
        db.addRecord(bookingSql, guestIdToBook, roomId, checkInDate.toString(), checkOutDate.toString(), (int)nights, totalPrice, "Confirmed");
        
        String updateRoomSql = "UPDATE room_table SET status = 'booked' WHERE room_id = ?";
        db.updateRecord(updateRoomSql, roomId);

        System.out.println("\n✅ Booking successful! Total Price: " + totalPrice);
    }
    
    // -------------------------------------------------
    // CHECK-IN LOGIC
    // -------------------------------------------------

    public void checkInGuest(Scanner sc) {
        System.out.println("\n--- Guest Check-in ---");
        
        System.out.print("Enter Booking ID to Check-in: ");
        int bookingId;
        try {
            bookingId = sc.nextInt();
            sc.nextLine();
        } catch (java.util.InputMismatchException e) {
            System.out.println("❌ Invalid Booking ID. Operation cancelled.");
            sc.nextLine();
            return;
        }

        int roomId = -1;
        
        String bookingCheckSql = "SELECT room_id, booking_status FROM booking_table WHERE booking_id = ?";
        try (PreparedStatement ps = config.connectDB().prepareStatement(bookingCheckSql)) { 
            ps.setInt(1, bookingId);
            ResultSet rs = ps.executeQuery();
            
            if (rs.next()) {
                roomId = rs.getInt("room_id");
                String status = rs.getString("booking_status");
                
                if (status.equalsIgnoreCase("Checked-In") || status.equalsIgnoreCase("Checked-Out")) {
                    System.out.println("❌ Booking " + bookingId + " is already " + status + ".");
                    return;
                }
                if (!status.equalsIgnoreCase("Confirmed")) {
                     System.out.println("❌ Booking status is not Confirmed. Cannot check-in.");
                    return;
                }
                
            } else {
                System.out.println("❌ Booking ID not found.");
                return;
            }
        } catch (SQLException e) {
            System.out.println("❌ Database error during check-in verification: " + e.getMessage());
            return;
        }

        String updateBookingSql = "UPDATE booking_table SET booking_status = 'Checked-In' WHERE booking_id = ?";
        db.updateRecord(updateBookingSql, bookingId);
        
        roomManager.updateRoomStatus(roomId, "occupied");

        System.out.println("✅ Check-in complete for Booking ID: " + bookingId + ".");
        System.out.println("    Room " + roomId + " status is now: OCCUPIED.");
    }

    // -------------------------------------------------
    // CHECK-OUT & BILLING LOGIC
    // -------------------------------------------------
    
    public void checkoutProcess(Scanner sc) {
        System.out.println("\n--- Guest Check-out and Billing (Room Charges Only) ---");
        
        System.out.print("Enter Booking ID to Check-out: ");
        int bookingId;
        try {
            bookingId = sc.nextInt();
            sc.nextLine();
        } catch (java.util.InputMismatchException e) {
            System.out.println("❌ Invalid Booking ID. Operation cancelled.");
            sc.nextLine();
            return;
        }

        double roomCharges = 0;
        int roomId = -1;
        int guestId = -1;

        String roomSql = "SELECT room_id, guest_id, total_price FROM booking_table WHERE booking_id = ? AND (booking_status = 'Checked-In' OR booking_status = 'Confirmed')";
        try (PreparedStatement ps = config.connectDB().prepareStatement(roomSql)) { 
            ps.setInt(1, bookingId);
            ResultSet rs = ps.executeQuery();
            
            if (rs.next()) {
                roomId = rs.getInt("room_id");
                guestId = rs.getInt("guest_id");
                roomCharges = rs.getDouble("total_price");
            } else {
                System.out.println("❌ Booking ID not found or booking is not yet Checked-In/Confirmed.");
                return;
            }
        } catch (SQLException e) {
            System.out.println("❌ Database error during billing: " + e.getMessage());
            return;
        }

        double totalBill = roomCharges;

        System.out.println("\n--- BILL SUMMARY for Booking ID: " + bookingId + " (Guest ID: " + guestId + ") ---");
        System.out.printf("  TOTAL AMOUNT DUE: %.2f (Room Charges Only)\n", totalBill);
        System.out.println("-------------------------------------");

        
        
        System.out.print("Enter Payment Method (Cash/Card): ");
        String paymentMethod = sc.nextLine();
        
        String paymentSql = "INSERT INTO payment_table (booking_id, amount, payment_method) VALUES (?, ?, ?)";
        db.addRecord(paymentSql, bookingId, totalBill, paymentMethod);

        String updateBookingSql = "UPDATE booking_table SET booking_status = 'Checked-Out' WHERE booking_id = ?";
        db.updateRecord(updateBookingSql, bookingId);
        
        roomManager.updateRoomStatus(roomId, "available");

        System.out.println("✅ Check-out complete. Room " + roomId + " is now available.");
    }
    
    // -------------------------------------------------
    // REPORTING LOGIC
    // -------------------------------------------------
    
    public void generateBookingReport() {
        System.out.println("\n===== BOOKING REPORT =====");
        String sql = "SELECT " +
                     "b.booking_id, g.full_name AS guest_name, r.room_no, " +
                     "b.check_in_date, b.check_out_date, b.total_price, b.booking_status " +
                     "FROM booking_table b " +
                     "JOIN guest_table g ON b.guest_id = g.guest_id " +
                     "JOIN room_table r ON b.room_id = r.room_id " +
                     "ORDER BY b.booking_id DESC";
        
        String[] headers = {"Booking ID", "Guest Name", "Room No", "Check-in", "Check-out", "Total Price", "Status"};
        String[] cols = {"booking_id", "guest_name", "room_no", "check_in_date", "check_out_date", "total_price", "booking_status"};
        
        db.viewRecords(sql, headers, cols);
    }
}