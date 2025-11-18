package config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.ResultSetMetaData;
import java.sql.Timestamp;

public class config {
    
    // Connection Method to SQLITE
    public static Connection connectDB() {
        Connection con = null;
        try {
            Class.forName("org.sqlite.JDBC"); // Load the SQLite JDBC driver
            con = DriverManager.getConnection("jdbc:sqlite:RS.db"); // Establish connection
            System.out.println("Connection Successful");
        } catch (Exception e) {
            System.out.println("Connection Failed: " + e);
        }
        return con;
    }

    // ORIGINAL METHOD: For INSERT operations
    public void addRecord(String sql, Object... values) {
        try (Connection conn = this.connectDB(); 
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            // Loop through the values and set them in the prepared statement dynamically
            for (int i = 0; i < values.length; i++) {
                if (values[i] instanceof Integer) {
                    pstmt.setInt(i + 1, (Integer) values[i]); 
                } else if (values[i] instanceof Double) {
                    pstmt.setDouble(i + 1, (Double) values[i]); 
                } else if (values[i] instanceof Float) {
                    pstmt.setFloat(i + 1, (Float) values[i]); 
                } else if (values[i] instanceof Long) {
                    pstmt.setLong(i + 1, (Long) values[i]); 
                } else if (values[i] instanceof Boolean) {
                    pstmt.setBoolean(i + 1, (Boolean) values[i]); 
                } else if (values[i] instanceof java.util.Date) {
                    pstmt.setDate(i + 1, new java.sql.Date(((java.util.Date) values[i]).getTime())); 
                } else if (values[i] instanceof java.sql.Date) {
                    pstmt.setDate(i + 1, (java.sql.Date) values[i]); 
                } else if (values[i] instanceof java.sql.Timestamp) {
                    pstmt.setTimestamp(i + 1, (java.sql.Timestamp) values[i]); 
                } else {
                    pstmt.setString(i + 1, values[i].toString()); // Default to String for other types
                }
            }

            pstmt.executeUpdate();
            System.out.println("Record added successfully!");
        } catch (SQLException e) {
            System.out.println("Error adding record: " + e.getMessage());
        }
    }

    // ORIGINAL METHOD: Dynamic view method to display records from any table
    public void viewRecords(String sqlQuery, String[] columnHeaders, String[] columnNames) {
        if (columnHeaders.length != columnNames.length) {
            System.out.println("Error: Mismatch between column headers and column names.");
            return;
        }

        try (Connection conn = this.connectDB();
             PreparedStatement pstmt = conn.prepareStatement(sqlQuery);
             ResultSet rs = pstmt.executeQuery()) {

            boolean found = false;
            
            // Calculate separator width
            int totalWidth = 0;
            for(String header : columnHeaders) {
                 totalWidth += 22; // 20 for column width + 2 for padding "| "
            }
            String separator = new String(new char[totalWidth + 1]).replace('\0', '-');
            
            // Print Headers
            StringBuilder headerLine = new StringBuilder();
            headerLine.append(separator).append("\n| ");
            for (String header : columnHeaders) {
                headerLine.append(String.format("%-20s | ", header)); 
            }
            headerLine.append("\n").append(separator);

            System.out.println(headerLine.toString());

            // Print Rows
            while (rs.next()) {
                found = true;
                StringBuilder row = new StringBuilder("| ");
                for (String colName : columnNames) {
                    Object value = rs.getObject(colName);
                    
                    if (value instanceof Double) {
                        row.append(String.format("%-20.2f | ", (Double) value));
                    } else {
                        String strValue = value != null ? value.toString() : "";
                        row.append(String.format("%-20s | ", strValue)); 
                    }
                }
                System.out.println(row.toString());
            }
            
            if(!found) {
                System.out.println("| --- No records found. " + new String(new char[totalWidth - 25]).replace('\0', '-') + " |");
            }
            System.out.println(separator);

        } catch (SQLException e) {
            System.out.println("Error retrieving records: " + e.getMessage());
        }
    }
    
    // ORIGINAL METHOD: UPDATE METHOD (VOID)
    public void updateRecord(String sql, Object... values) {
        try (Connection conn = this.connectDB(); 
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            for (int i = 0; i < values.length; i++) {
                if (values[i] instanceof Integer) {
                    pstmt.setInt(i + 1, (Integer) values[i]); 
                } else if (values[i] instanceof Double) {
                    pstmt.setDouble(i + 1, (Double) values[i]); 
                } else if (values[i] instanceof Float) {
                    pstmt.setFloat(i + 1, (Float) values[i]); 
                } else if (values[i] instanceof Long) {
                    pstmt.setLong(i + 1, (Long) values[i]); 
                } else if (values[i] instanceof Boolean) {
                    pstmt.setBoolean(i + 1, (Boolean) values[i]); 
                } else if (values[i] instanceof java.util.Date) {
                    pstmt.setDate(i + 1, new java.sql.Date(((java.util.Date) values[i]).getTime())); 
                } else if (values[i] instanceof java.sql.Date) {
                    pstmt.setDate(i + 1, (java.sql.Date) values[i]); 
                } else if (values[i] instanceof java.sql.Timestamp) {
                    pstmt.setTimestamp(i + 1, (java.sql.Timestamp) values[i]); 
                } else {
                    pstmt.setString(i + 1, values[i].toString()); 
                }
            }

            pstmt.executeUpdate();
            System.out.println("Record updated successfully!");
        } catch (SQLException e) {
            System.out.println("Error updating record: " + e.getMessage());
        }
    }
    
    // ORIGINAL METHOD: DELETE METHOD (VOID)
    public void deleteRecord(String sql, Object... values) {
        try (Connection conn = this.connectDB();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            for (int i = 0; i < values.length; i++) {
                if (values[i] instanceof Integer) {
                    pstmt.setInt(i + 1, (Integer) values[i]); 
                } else {
                    pstmt.setString(i + 1, values[i].toString()); 
                }
            }

            pstmt.executeUpdate();
            System.out.println("Record deleted successfully!");
        } catch (SQLException e) {
            System.out.println("Error deleting record: " + e.getMessage());
        }
    }
    
    // -----------------------------------------------
    // NEW UTILITY METHOD: EXECUTE CUD (Returns boolean)
    // -----------------------------------------------

    /**
     * Executes INSERT, UPDATE, or DELETE and returns a boolean indicating success (rows affected > 0).
     * Ito ang gagamitin ng Manager classes para sa validation.
     * @param sql The SQL statement.
     * @param params The parameters for the SQL statement.
     * @return true if one or more rows were affected, false otherwise.
     */
    public boolean executeCUD(String sql, Object... params) {
        try (Connection conn = this.connectDB();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            // Loop through the parameters and set them dynamically
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            
            int rowsAffected = ps.executeUpdate();
            return rowsAffected > 0;
            
        } catch (SQLException e) {
            System.out.println("❌ Database Error [EXECUTE CUD]: " + e.getMessage());
            return false;
        }
    }
    
    // -----------------------------------------------
    // NEW UTILITY METHOD: QUERY RECORD (Returns single Object)
    // -----------------------------------------------

    /**
     * Executes a SELECT query and returns the first value from the first column.
     * Ito ay ginagamit para kumuha ng single value (e.g., room rate, max ID).
     * @param sql The SQL SELECT statement.
     * @param params The parameters for the SQL statement.
     * @return The object value from the first column, or null if an error occurs or no result.
     */
    public Object queryRecord(String sql, Object... params) {
        try (Connection conn = this.connectDB();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            // Loop through the parameters and set them dynamically
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getObject(1); // Return the first column of the first row
                }
            }
        } catch (SQLException e) {
            System.out.println("❌ Database Error [QUERY RECORD]: " + e.getMessage());
        }
        return null; // Return null if no result or error
    }
}

public boolean addRecord(String sql, Object... params) {
    try (Connection conn = connectDB(); 
         PreparedStatement ps = conn.prepareStatement(sql)) {

        // Set parameters (String, Double, Int, etc.)
        for (int i = 0; i < params.length; i++) {
            ps.setObject(i + 1, params[i]);
        }

        int rowsAffected = ps.executeUpdate();
        return rowsAffected > 0; // ✅ Ibalik ang TRUE kung successful
        
    } catch (SQLException e) {
        System.out.println("Error adding record: [SQL ERROR] " + e.getMessage());
        return false; // ❌ Ibalik ang FALSE kung may error
    }
}