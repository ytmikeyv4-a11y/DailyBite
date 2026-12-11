package com.dailybite.admin.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.dailybite.shared.model.CloudOrderEvent;
import com.dailybite.shared.model.CloudTiffinEvent;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Permanent SQLite ledger for DailyBite Admin storing all auto-accepted Customer orders and tiffins.
 */
public class AdminDbHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "dailybite_admin_records.db";
    private static final int DB_VERSION = 1;

    public static final String TABLE_ORDERS = "admin_orders";
    public static final String TABLE_TIFFINS = "admin_tiffins";

    public static final class AdminOrder {
        public final int id;
        public final String orderNo;
        public final String customerName;
        public final String phone;
        public final String address;
        public final String itemsSummary;
        public final int totalAmount;
        public final String status;
        public final String createdAt;
        public final long epochMs;

        public AdminOrder(int id, String orderNo, String customerName, String phone, String address,
                          String itemsSummary, int totalAmount, String status, String createdAt, long epochMs) {
            this.id = id;
            this.orderNo = orderNo;
            this.customerName = customerName;
            this.phone = phone;
            this.address = address;
            this.itemsSummary = itemsSummary;
            this.totalAmount = totalAmount;
            this.status = status;
            this.createdAt = createdAt;
            this.epochMs = epochMs;
        }
    }

    public static final class AdminTiffin {
        public final int id;
        public final String passId;
        public final String planName;
        public final String mealStyle;
        public final String duration;
        public final int monthlyPrice;
        public final String customerName;
        public final String phone;
        public final String address;
        public final String startDate;
        public final String status;
        public final long epochMs;

        public AdminTiffin(int id, String passId, String planName, String mealStyle, String duration,
                           int monthlyPrice, String customerName, String phone, String address,
                           String startDate, String status, long epochMs) {
            this.id = id;
            this.passId = passId;
            this.planName = planName;
            this.mealStyle = mealStyle;
            this.duration = duration;
            this.monthlyPrice = monthlyPrice;
            this.customerName = customerName;
            this.phone = phone;
            this.address = address;
            this.startDate = startDate;
            this.status = status;
            this.epochMs = epochMs;
        }
    }

    public static final class AdminStats {
        public int totalOrders;
        public int preparingOrders;
        public int outForDeliveryOrders;
        public int deliveredOrders;
        public int orderRevenue;
        public int totalTiffins;
        public int tiffinRevenue;
    }

    public AdminDbHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_ORDERS + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "order_no TEXT UNIQUE NOT NULL, " +
                "customer_name TEXT, " +
                "phone TEXT, " +
                "address TEXT, " +
                "items_summary TEXT, " +
                "total_amount INTEGER, " +
                "status TEXT, " +
                "created_at TEXT, " +
                "epoch_ms INTEGER)");

        db.execSQL("CREATE TABLE " + TABLE_TIFFINS + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "pass_id TEXT UNIQUE NOT NULL, " +
                "plan_name TEXT, " +
                "meal_style TEXT, " +
                "duration TEXT, " +
                "monthly_price INTEGER, " +
                "customer_name TEXT, " +
                "phone TEXT, " +
                "address TEXT, " +
                "start_date TEXT, " +
                "status TEXT, " +
                "epoch_ms INTEGER)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Preserves existing history records across upgrades
    }

    public boolean insertOrderIfNew(CloudOrderEvent event) {
        if (event == null || event.orderNo == null || event.orderNo.trim().isEmpty()) return false;
        ContentValues cv = new ContentValues();
        cv.put("order_no", event.orderNo.trim());
        cv.put("customer_name", event.customerName);
        cv.put("phone", event.phone);
        cv.put("address", event.address);
        cv.put("items_summary", event.itemsSummary);
        cv.put("total_amount", event.totalAmount);
        cv.put("status", event.status);
        cv.put("created_at", event.createdAt);
        cv.put("epoch_ms", event.epochMs);

        long res = getWritableDatabase().insertWithOnConflict(
                TABLE_ORDERS, null, cv, SQLiteDatabase.CONFLICT_IGNORE);
        return res != -1L;
    }

    public boolean insertTiffinIfNew(CloudTiffinEvent event) {
        if (event == null || event.passId == null || event.passId.trim().isEmpty()) return false;
        ContentValues cv = new ContentValues();
        cv.put("pass_id", event.passId.trim());
        cv.put("plan_name", event.planName);
        cv.put("meal_style", event.mealStyle);
        cv.put("duration", event.duration);
        cv.put("monthly_price", event.monthlyPrice);
        cv.put("customer_name", event.customerName);
        cv.put("phone", event.phone);
        cv.put("address", event.address);
        cv.put("start_date", event.startDate);
        cv.put("status", event.status);
        cv.put("epoch_ms", event.epochMs);

        long res = getWritableDatabase().insertWithOnConflict(
                TABLE_TIFFINS, null, cv, SQLiteDatabase.CONFLICT_IGNORE);
        return res != -1L;
    }

    public void updateOrderStatus(String orderNo, String newStatus) {
        if (orderNo == null || newStatus == null) return;
        ContentValues cv = new ContentValues();
        cv.put("status", newStatus);
        getWritableDatabase().update(TABLE_ORDERS, cv, "order_no = ?", new String[]{orderNo});
    }

    public List<AdminOrder> getOrders(String filterCategory, String searchQuery) {
        List<AdminOrder> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT id, order_no, customer_name, phone, address, items_summary, total_amount, status, created_at, epoch_ms FROM "
                        + TABLE_ORDERS + " WHERE 1=1");
        List<String> args = new ArrayList<>();

        if ("AUTO_ACCEPTED".equals(filterCategory)) {
            sql.append(" AND (status LIKE '%Auto-Accepted%' OR status LIKE '%Preparing%')");
        } else if ("OUT".equals(filterCategory)) {
            sql.append(" AND status LIKE '%Out for Delivery%'");
        } else if ("DELIVERED".equals(filterCategory)) {
            sql.append(" AND status LIKE '%Delivered%'");
        }

        String q = searchQuery != null ? searchQuery.trim() : "";
        if (!q.isEmpty()) {
            sql.append(" AND (order_no LIKE ? OR customer_name LIKE ? OR phone LIKE ? OR address LIKE ? OR items_summary LIKE ?)");
            String like = "%" + q + "%";
            for (int i = 0; i < 5; i++) args.add(like);
        }
        sql.append(" ORDER BY epoch_ms DESC, id DESC");

        Cursor c = getReadableDatabase().rawQuery(sql.toString(), args.toArray(new String[0]));
        while (c.moveToNext()) {
            list.add(new AdminOrder(
                    c.getInt(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4),
                    c.getString(5), c.getInt(6), c.getString(7), c.getString(8), c.getLong(9)
            ));
        }
        c.close();
        return list;
    }

    public List<AdminTiffin> getTiffins(String searchQuery) {
        List<AdminTiffin> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT id, pass_id, plan_name, meal_style, duration, monthly_price, customer_name, phone, address, start_date, status, epoch_ms FROM "
                        + TABLE_TIFFINS + " WHERE 1=1");
        List<String> args = new ArrayList<>();

        String q = searchQuery != null ? searchQuery.trim() : "";
        if (!q.isEmpty()) {
            sql.append(" AND (pass_id LIKE ? OR plan_name LIKE ? OR customer_name LIKE ? OR phone LIKE ? OR address LIKE ?)");
            String like = "%" + q + "%";
            for (int i = 0; i < 5; i++) args.add(like);
        }
        sql.append(" ORDER BY epoch_ms DESC, id DESC");

        Cursor c = getReadableDatabase().rawQuery(sql.toString(), args.toArray(new String[0]));
        while (c.moveToNext()) {
            list.add(new AdminTiffin(
                    c.getInt(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4),
                    c.getInt(5), c.getString(6), c.getString(7), c.getString(8), c.getString(9),
                    c.getString(10), c.getLong(11)
            ));
        }
        c.close();
        return list;
    }

    public AdminStats getStats() {
        AdminStats s = new AdminStats();
        SQLiteDatabase db = getReadableDatabase();

        Cursor c1 = db.rawQuery("SELECT status, total_amount FROM " + TABLE_ORDERS, null);
        while (c1.moveToNext()) {
            s.totalOrders++;
            s.orderRevenue += c1.getInt(1);
            String st = c1.getString(0);
            if (st != null && st.contains("Delivered")) {
                s.deliveredOrders++;
            } else if (st != null && st.contains("Out for Delivery")) {
                s.outForDeliveryOrders++;
            } else {
                s.preparingOrders++;
            }
        }
        c1.close();

        Cursor c2 = db.rawQuery("SELECT monthly_price FROM " + TABLE_TIFFINS, null);
        while (c2.moveToNext()) {
            s.totalTiffins++;
            s.tiffinRevenue += c2.getInt(0);
        }
        c2.close();
        return s;
    }

    public String buildSummaryReport() {
        AdminStats s = getStats();
        String dateStr = new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(new Date());
        StringBuilder sb = new StringBuilder();
        sb.append("DailyBite Rajkot — Admin Ledger Report\n");
        sb.append("Generated: ").append(dateStr).append("\n\n");
        sb.append("Doorstep Orders: ").append(s.totalOrders).append(" (₹").append(s.orderRevenue).append(")\n");
        sb.append("• Auto-Accepted / Preparing: ").append(s.preparingOrders).append("\n");
        sb.append("• Out for Delivery: ").append(s.outForDeliveryOrders).append("\n");
        sb.append("• Delivered: ").append(s.deliveredOrders).append("\n\n");
        sb.append("Monthly Tiffin Passes: ").append(s.totalTiffins).append(" (₹").append(s.tiffinRevenue).append("/mo)\n");
        sb.append("Combined Value: ₹").append(s.orderRevenue + s.tiffinRevenue).append("\n\n");

        List<AdminOrder> recent = getOrders("ALL", "");
        if (!recent.isEmpty()) {
            sb.append("--- RECENT DOORSTEP ORDERS ---\n");
            int cap = Math.min(recent.size(), 25);
            for (int i = 0; i < cap; i++) {
                AdminOrder o = recent.get(i);
                sb.append("#").append(o.orderNo).append(" | ₹").append(o.totalAmount)
                        .append(" | ").append(o.customerName).append(" (").append(o.phone).append(")\n")
                        .append("Items: ").append(o.itemsSummary).append("\n")
                        .append("Addr: ").append(o.address).append(" | ").append(o.status).append("\n\n");
            }
        }
        return sb.toString();
    }

    public void clearAllRecords() {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_ORDERS, null, null);
        db.delete(TABLE_TIFFINS, null, null);
    }
}
