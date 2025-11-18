package resortsystem;

import config.config;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Scanner;

public class GuestManager {
    private final config config;
    
    // Inayos na Status Constants: Ginamitan ng hyphen (-) para tumugma sa database (e.g., image_3c90c0.png)
    private static final String STATUS_CONFIRMED = "Confirmed";
    private static final String STATUS_CHECKED_IN = "Checked-In";
    private static final String STATUS_CHECKED_OUT = "Checked-Out"; // Ginamit ang hyphen dito
    private static final String STATUS_CANCELLED = "Cancelled";
    private static final String STATUS_PENDING = "Pending";

    public GuestManager(config config) {
        this.config = config;
    }

    // Utility: Check if a room is available for a given period
    public boolean isRoomAvailable(int roomId, LocalDate checkIn, LocalDate checkOut) {
        String sql = "SELECT COUNT(*) FROM booking_table " +
                     // Gumamit ng consistent STATUS_CHECKED_IN
                     "WHERE room_id = ? AND booking_status IN ('" + STATUS_CONFIRMED + "', '" + STATUS_CHECKED_IN + "') " +
                     "AND check_in_date < ? AND check_out_date > ?";

        Object result = config.queryRecord(sql, roomId, checkOut.toString(), checkIn.toString());
        
        if (result instanceof Number) {
            return ((Number) result).intValue() == 0;
        }
        return false; 
    }
    
    // Utility: Get room rate
    public double getRoomRate(int roomId) {
        String sql = "SELECT rate_per_night FROM room_table WHERE room_id = ?";
        Object result = config.queryRecord(sql, roomId);
        
        if (result instanceof Number) {
            return ((Number) result).doubleValue();
        }
        return -1;
    }
    
    private String getGuestName(int guestId) {
        String sql = "SELECT full_name FROM guest_table WHERE guest_id = ?";
        Object result = config.queryRecord(sql, guestId);
        
        if (result instanceof String) {
            return (String) result;
        }
        return null;
    }

    // ----------------------------------------------------------------------------------
    // 1. BOOK ROOM
    // ----------------------------------------------------------------------------------
    public void bookRoom(Scanner sc, boolean isStaffBooking, int loggedInGuestId) {
        System.out.println("\n--- New Room Booking ---");
        
        int targetGuestId = -1;
        if (isStaffBooking) {
            System.out.print("Enter Guest ID for booking: ");
            try {
                targetGuestId = sc.nextInt();
                sc.nextLine();
            } catch (java.util.InputMismatchException e) {
                System.out.println("Invalid Guest ID input. Booking cancelled.");
                sc.nextLine();
                return;
            }
            if (getGuestName(targetGuestId) == null) {
                System.out.println("Guest ID " + targetGuestId + " not found.");
                return;
            }
        } else {
            targetGuestId = loggedInGuestId;
        }
        
        // CHECK if targetGuestId is valid
        if (targetGuestId == -1 || getGuestName(targetGuestId) == null) {
            System.out.println("Booking failed: Invalid Guest ID link.");
            return;
        }


        System.out.print("Enter Room ID to book: ");
        int roomId;
        try {
            roomId = sc.nextInt();
            sc.nextLine();
        } catch (java.util.InputMismatchException e) {
            System.out.println("Invalid Room ID input. Booking cancelled.");
            sc.nextLine();
            return;
        }

        System.out.print("Enter Check-in Date (YYYY-MM-DD): ");
        String checkInStr = sc.nextLine();
        System.out.print("Enter Check-out Date (YYYY-MM-DD): ");
        String checkOutStr = sc.nextLine();

        LocalDate checkIn, checkOut;
        try {
            checkIn = LocalDate.parse(checkInStr);
            checkOut = LocalDate.parse(checkOutStr);
        } catch (java.time.format.DateTimeParseException e) {
            System.out.println("Invalid date format. Use YYYY-MM-DD.");
            return;
        }

        if (checkIn.isEqual(checkOut) || checkIn.isAfter(checkOut)) {
            System.out.println("Check-out date must be after check-in date.");
            return;
        }
        
        if (checkIn.isBefore(LocalDate.now())) {
            System.out.println("Cannot book a room starting in the past.");
            return;
        }

        if (!isRoomAvailable(roomId, checkIn, checkOut)) {
            System.out.println("Room " + roomId + " is not available for the selected dates.");
            return;
        }

        double rate = getRoomRate(roomId);
        if (rate == -1) {
            System.out.println("Room ID " + roomId + " not found or rate is zero.");
            return;
        }

        long days = ChronoUnit.DAYS.between(checkIn, checkOut);
        double totalPrice = rate * days;
        
        System.out.println("\nBooking Details:");
        System.out.println("Room ID: " + roomId);
        System.out.println("Check-in: " + checkInStr);
        System.out.println("Check-out: " + checkOutStr);
        System.out.println("Nights: " + days);
        System.out.println("Rate per night: " + rate);
        System.out.println("Total Price: " + totalPrice);

        System.out.print("Confirm booking? (Y/N): ");
        if (!sc.nextLine().equalsIgnoreCase("Y")) {
            System.out.println("Booking cancelled by user.");
            return;
        }
        
        // Gumamit ng constant
        String status = STATUS_CONFIRMED; 
        
        String bookSql = "INSERT INTO booking_table (room_id, guest_id, check_in_date, check_out_date, num_of_nights, total_price, booking_status) VALUES (?, ?, ?, ?, ?, ?, ?)";
        config.addRecord(bookSql, roomId, targetGuestId, checkInStr, checkOutStr, (int)days, totalPrice, status);
        
        String roomUpdateSql = "UPDATE room_table SET status = ? WHERE room_id = ?";
        config.updateRecord(roomUpdateSql, "booked", roomId);
        
        System.out.println("\n✅ Booking successful! Status: Confirmed. Room status updated to booked.");
    }


    // ----------------------------------------------------------------------------------
    // 2. VIEW MY BOOKINGS (Guest Menu) - FIX: Tamang pagtawag sa viewRecords
    // ----------------------------------------------------------------------------------
    public void viewMyBookings(int guestId) {
        if (guestId == 0) {
            System.out.println("Error: Cannot view bookings. Guest ID not linked or invalid."); //
            return;
        }
        System.out.println("\n--- My Current Bookings ---");
        
        String sql = "SELECT b.booking_id, r.room_no, r.room_type, b.check_in_date, b.check_out_date, b.total_price, b.booking_status "
                   + "FROM booking_table b "
                   + "JOIN room_table r ON b.room_id = r.room_id "
                   + "JOIN guest_table g ON b.guest_id = g.guest_id "
                   + "WHERE b.guest_id = " + guestId + " "
                   + "ORDER BY b.booking_id DESC";
        
        String[] headers = {"Booking ID", "Room No", "Type", "Check-in", "Check-out", "Price", "Status"};
        String[] cols = {"booking_id", "room_no", "room_type", "check_in_date", "check_out_date", "total_price", "booking_status"};
        
        // Gumamit ng 3 arguments: sqlQuery, columnHeaders, columnNames
        config.viewRecords(sql, headers, cols); 
    }


    // ----------------------------------------------------------------------------------
    // 3. CHECK-IN GUEST (Staff Menu)
    // ----------------------------------------------------------------------------------
    public void checkInGuest(Scanner sc) {
        System.out.println("\n--- Guest Check-in ---");
        
        System.out.println("\n--- CURRENTLY CONFIRMED BOOKINGS (Check-in Date Today or Earlier) ---");
        String displaySql = "SELECT b.booking_id, g.full_name, r.room_no, b.check_in_date "
                            + "FROM booking_table b JOIN room_table r ON b.room_id = r.room_id "
                            + "JOIN guest_table g ON b.guest_id = g.guest_id "
                            // Gumamit ng consistent STATUS_CONFIRMED
                            + "WHERE b.booking_status = '" + STATUS_CONFIRMED + "' AND b.check_in_date <= DATE('now') "
                            + "ORDER BY b.check_in_date ASC"; 

        String[] headers = {"Booking ID", "Guest Name", "Room No", "Check-in Date"};
        String[] cols = {"booking_id", "full_name", "room_no", "check_in_date"};
        config.viewRecords(displaySql, headers, cols);
        
        System.out.print("\nEnter Booking ID to Check-in: ");
        int bookingId;
        try {
            bookingId = sc.nextInt();
            sc.nextLine();
        } catch (java.util.InputMismatchException e) {
            System.out.println("Invalid input. Operation cancelled.");
            sc.nextLine();
            return;
        }
        
        // Gumamit ng consistent STATUS_CHECKED_IN at STATUS_CONFIRMED
        String updateBookingSql = "UPDATE booking_table SET booking_status = '" + STATUS_CHECKED_IN + "' WHERE booking_id = ? AND booking_status = '" + STATUS_CONFIRMED + "'";
        if (config.executeCUD(updateBookingSql, bookingId)) {
            
            String getRoomIdSql = "SELECT room_id FROM booking_table WHERE booking_id = ?";
            Object result = config.queryRecord(getRoomIdSql, bookingId);
            int roomId = (result instanceof Integer) ? (Integer) result : -1;
            
            if (roomId != -1) {
                String updateRoomSql = "UPDATE room_table SET status = 'booked' WHERE room_id = ?";
                config.updateRecord(updateRoomSql, roomId);
            }
            
            System.out.println("✅ Check-in successful! Booking ID " + bookingId + " status updated to " + STATUS_CHECKED_IN + ".");
        } else {
            System.out.println("❌ Check-in failed. Booking ID not found, is already " + STATUS_CHECKED_IN + ", or Check-in date is in the future.");
        }
    }

    // ----------------------------------------------------------------------------------
    // 4. CHECK-OUT GUEST (Staff Menu)
    // ----------------------------------------------------------------------------------
    public void checkoutProcess(Scanner sc) {
        System.out.println("\n--- Guest Check-out and Billing ---");
        
        System.out.println("\n--- CURRENTLY CHECKED-IN GUESTS ---");
        String displaySql = "SELECT b.booking_id, g.full_name, r.room_no, b.total_price "
                            + "FROM booking_table b JOIN room_table r ON b.room_id = r.room_id "
                            + "JOIN guest_table g ON b.guest_id = g.guest_id "
                            // Gumamit ng consistent STATUS_CHECKED_IN
                            + "WHERE b.booking_status = '" + STATUS_CHECKED_IN + "' "
                            + "ORDER BY b.booking_id ASC"; 
        
        String[] headers = {"Booking ID", "Guest Name", "Room No", "Total Price"};
        String[] cols = {"booking_id", "full_name", "room_no", "total_price"};
        config.viewRecords(displaySql, headers, cols);

        System.out.print("\nEnter Booking ID to Check-out: ");
        int bookingId;
        try {
            bookingId = sc.nextInt();
            sc.nextLine();
        } catch (java.util.InputMismatchException e) {
            System.out.println("Invalid input. Operation cancelled.");
            sc.nextLine();
            return;
        }
        
        // Gumamit ng consistent STATUS_CHECKED_IN
        String getRoomIdSql = "SELECT room_id FROM booking_table WHERE booking_id = ? AND booking_status = '" + STATUS_CHECKED_IN + "'";
        Object result = config.queryRecord(getRoomIdSql, bookingId);
        int roomId = (result instanceof Integer) ? (Integer) result : -1;

        // Gumamit ng consistent STATUS_CHECKED_OUT at STATUS_CHECKED_IN
        String updateBookingSql = "UPDATE booking_table SET booking_status = '" + STATUS_CHECKED_OUT + "' WHERE booking_id = ? AND booking_status = '" + STATUS_CHECKED_IN + "'";
        if (config.executeCUD(updateBookingSql, bookingId)) {
            System.out.println("✅ Check-out successful for Booking ID " + bookingId + ".");
            
            if (roomId != -1) {
                String updateRoomSql = "UPDATE room_table SET status = 'available' WHERE room_id = ?";
                config.updateRecord(updateRoomSql, roomId);
                System.out.println("Room " + roomId + " status updated to 'available'.");
            }
            
        } else {
            System.out.println("❌ Check-out failed. Booking ID not found or guest is not " + STATUS_CHECKED_IN + ".");
        }
    }


    // ----------------------------------------------------------------------------------
    // 5. CANCEL BOOKING (Staff Menu) - FIX: Gumamit ng executeCUD
    // ----------------------------------------------------------------------------------
    public void cancelBooking(Scanner sc) {
        System.out.println("\n--- Cancel Confirmed Booking ---");
        
        System.out.println("\n--- Active Bookings Eligible for Cancellation ---");
        String displaySql = "SELECT b.booking_id, g.full_name, r.room_no, b.booking_status "
                            + "FROM booking_table b JOIN room_table r ON b.room_id = r.room_id "
                            + "JOIN guest_table g ON b.guest_id = g.guest_id "
                            // Gumamit ng consistent STATUS_CONFIRMED at STATUS_PENDING
                            + "WHERE b.booking_status IN ('" + STATUS_CONFIRMED + "', '" + STATUS_PENDING + "') "
                            + "ORDER BY b.booking_id ASC"; 
        
        String[] headers = {"Booking ID", "Guest Name", "Room No", "Status"};
        String[] cols = {"booking_id", "full_name", "room_no", "booking_status"};
        config.viewRecords(displaySql, headers, cols);

        System.out.print("\nEnter Booking ID to CANCEL: ");
        int bookingId;
        try {
            bookingId = sc.nextInt();
            sc.nextLine();
        } catch (java.util.InputMismatchException e) {
            System.out.println("Invalid input. Operation cancelled.");
            sc.nextLine();
            return;
        }

        // Gumamit ng consistent STATUS_CONFIRMED at STATUS_PENDING
        String getRoomIdSql = "SELECT room_id FROM booking_table WHERE booking_id = ? AND booking_status IN ('" + STATUS_CONFIRMED + "', '" + STATUS_PENDING + "')";
        Object result = config.queryRecord(getRoomIdSql, bookingId);
        int roomId = (result instanceof Integer) ? (Integer) result : -1;
        
        // Gumamit ng consistent STATUS_CANCELLED
        String updateBookingSql = "UPDATE booking_table SET booking_status = '" + STATUS_CANCELLED + "' WHERE booking_id = ? AND booking_status IN ('" + STATUS_CONFIRMED + "', '" + STATUS_PENDING + "')";
        if (config.executeCUD(updateBookingSql, bookingId)) { 
            System.out.println("✅ Booking ID " + bookingId + " has been cancelled.");
            
            if (roomId != -1) {
                String updateRoomSql = "UPDATE room_table SET status = 'available' WHERE room_id = ?";
                config.updateRecord(updateRoomSql, roomId);
                System.out.println("Room " + roomId + " status updated to 'available'.");
            }
        } else {
            System.out.println("❌ Cancellation failed. Booking ID not found or is already Checked-In/" + STATUS_CANCELLED + ".");
        }
    }

    // ----------------------------------------------------------------------------------
    // 6. GENERATE PAYMENT RECEIPT (Staff Menu) - Dito ang FIX: Inihiwalay ang Read sa Write
    // ----------------------------------------------------------------------------------
    public void generatePaymentReceipt(Scanner sc) {
        System.out.println("\n--- Generate Payment Receipt ---");
        
        // Ginamit ang STATUS_CHECKED_OUT na may hyphen (-)
        final String CHECK_OUT_STATUS = STATUS_CHECKED_OUT; 
        
        System.out.println("\n--- BOOKINGS FOR RECEIPT GENERATION ---");
        
        // Query para ipakita ang mga bookings na checked out pero walang resibo
        String displaySql = "SELECT b.booking_id, g.full_name, r.room_no, b.total_price "
                            + "FROM booking_table b JOIN room_table r ON b.room_id = r.room_id "
                            + "JOIN guest_table g ON b.guest_id = g.guest_id "
                            + "WHERE b.booking_status = ? AND b.receipt_generated IS NULL"; 
        
        // Gumamit ng custom print function dahil ang config.viewRecords ay hindi naghe-handle ng parameters sa WHERE clause
        printReceiptList(displaySql, CHECK_OUT_STATUS); 
        
        System.out.print("\nEnter Booking ID to generate Receipt (or 0 to cancel): ");
        int bookingId;
        try {
            bookingId = sc.nextInt();
            sc.nextLine();
        } catch (java.util.InputMismatchException e) {
            System.out.println("Invalid input. Operation cancelled.");
            sc.nextLine();
            return;
        }
        
        if (bookingId <= 0) return; // Cancelled

        // Temporary variables para ilagay ang data mula sa ResultSet
        String guestName = null;
        String roomNo = null;
        String checkIn = null;
        String checkOut = null;
        double totalPrice = -1;

        // Query para kumuha ng detalye ng isang booking
        String detailSql = "SELECT b.total_price, g.full_name, r.room_no, b.check_in_date, b.check_out_date "
                            + "FROM booking_table b JOIN room_table r ON b.room_id = r.room_id "
                            + "JOIN guest_table g ON b.guest_id = g.guest_id "
                            + "WHERE b.booking_id = ? AND b.booking_status = ? AND b.receipt_generated IS NULL";
        
        // Unang Try Block: Para kumuha ng detalye at isara agad ang koneksyon (Read Operation)
        try (Connection conn = config.connectDB();
            PreparedStatement ps = conn.prepareStatement(detailSql)) {
            
            ps.setInt(1, bookingId);
            ps.setString(2, CHECK_OUT_STATUS);
            
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                // I-store ang data sa temporary variables
                totalPrice = rs.getDouble("total_price");
                guestName = rs.getString("full_name");
                roomNo = rs.getString("room_no");
                checkIn = rs.getString("check_in_date");
                checkOut = rs.getString("check_out_date");
            }
            // Connection is automatically closed here (dahil sa try-with-resources)
        } catch (SQLException e) {
            System.out.println("Error reading booking details: " + e.getMessage());
            return;
        }
        
        // Pangalawang Block: Titingnan kung may nakuhang data at magpo-print/update
        if (guestName != null) {
            // 1. I-print ang Resibo
            System.out.println("\n=======================================");
            System.out.println("        OFFICIAL PAYMENT RECEIPT       ");
            System.out.println("=======================================");
            System.out.println("Receipt ID: " + bookingId);
            System.out.println("Guest Name: " + guestName);
            System.out.println("Room No:    " + roomNo);
            System.out.println("Stay Dates: " + checkIn + " to " + checkOut);
            System.out.println("---------------------------------------");
            System.out.printf("Total Amount Paid: $%.2f\n", totalPrice);
            System.out.println("Date Issued: " + LocalDate.now());
            System.out.println("=======================================\n");

            // 2. I-update ang database (Gamit ang hiwalay na koneksyon ng executeCUD - Write Operation)
            String updateReceiptSql = "UPDATE booking_table SET receipt_generated = ? WHERE booking_id = ?";
            if(config.executeCUD(updateReceiptSql, LocalDate.now().toString(), bookingId)) {
                System.out.println("✅ Receipt successfully recorded in database.");
            } else {
                // Warning message if executeCUD failed (Ito ang warning na iniiwasan)
                System.out.println("⚠️ Warning: Receipt was displayed but failed to update database record.");
            }

        } else {
            System.out.println("❌ Receipt generation failed. Booking ID not found, not " + CHECK_OUT_STATUS + ", or Receipt already generated.");
        }
    }


    // IDINAGDAG NA UTILITY METHOD: printReceiptList
    private void printReceiptList(String sqlQuery, String status) {
        String[] headers = {"Booking ID", "Guest Name", "Room No", "Total Price"};
        String[] cols = {"booking_id", "full_name", "room_no", "total_price"};
        
        try (Connection conn = config.connectDB();
            PreparedStatement pstmt = conn.prepareStatement(sqlQuery)) {
            
            pstmt.setString(1, status); // Set ang CHECK_OUT_STATUS
            
            try (ResultSet rs = pstmt.executeQuery()) {
                // Re-implementing simplified viewRecords logic here
                int totalWidth = 0;
                for(String header : headers) { totalWidth += 22; }
                String separator = new String(new char[totalWidth + 1]).replace('\0', '-');

                // Print Headers
                StringBuilder headerLine = new StringBuilder();
                headerLine.append(separator).append("\n| ");
                for (String header : headers) {
                    headerLine.append(String.format("%-20s | ", header)); 
                }
                headerLine.append("\n").append(separator);
                System.out.println(headerLine.toString());

                boolean found = false;
                while (rs.next()) {
                    found = true;
                    StringBuilder row = new StringBuilder("| ");
                    for (String colName : cols) {
                        Object value = rs.getObject(colName);
                        String strValue = value != null ? value.toString() : "";
                        row.append(String.format("%-20s | ", strValue)); 
                    }
                    System.out.println(row.toString());
                }

                if(!found) {
                    System.out.println("| --- No records found. " + new String(new char[totalWidth - 25]).replace('\0', '-') + " |");
                }
                System.out.println(separator);
            }

        } catch (SQLException e) {
            System.out.println("Error displaying receipt list: " + e.getMessage());
        }
    }
    
    // ----------------------------------------------------------------------------------
    // 7. GENERATE BOOKING REPORT (Admin Menu)
    // ----------------------------------------------------------------------------------
    public void generateBookingReport() {
        System.out.println("\n--- Booking Report (All Bookings) ---");
        String sql = "SELECT b.booking_id, g.full_name, r.room_no, b.check_in_date, b.check_out_date, b.total_price, b.booking_status "
                   + "FROM booking_table b JOIN room_table r ON b.room_id = r.room_id "
                   + "JOIN guest_table g ON b.guest_id = g.guest_id "
                   + "ORDER BY b.booking_id DESC";
        
        String[] headers = {"ID", "Guest Name", "Room No", "Check-in", "Check-out", "Price", "Status"};
        String[] cols = {"booking_id", "full_name", "room_no", "check_in_date", "check_out_date", "total_price", "booking_status"};
        config.viewRecords(sql, headers, cols);
    }
}