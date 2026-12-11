package com.dailybite.rajkot.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.dailybite.rajkot.model.CartItem;
import com.dailybite.rajkot.model.MenuItem;
import com.dailybite.rajkot.model.OrderRecord;
import com.dailybite.rajkot.model.TiffinSubscription;
import com.dailybite.rajkot.model.UserRecord;
import com.dailybite.rajkot.util.AuthValidator;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class DailyBiteDbHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "dailybite_rajkot.db";
    private static final int DATABASE_VERSION = 3;

    public static final String TABLE_MENU = "menu_items";
    public static final String TABLE_CART = "cart_items";
    public static final String TABLE_ORDERS = "orders";
    public static final String TABLE_TIFFINS = "tiffin_subscriptions";
    public static final String TABLE_USERS = "users";

    public DailyBiteDbHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_MENU + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "name TEXT NOT NULL," +
                "category TEXT NOT NULL," +
                "description TEXT," +
                "price INTEGER NOT NULL," +
                "badge TEXT," +
                "emoji TEXT," +
                "image_asset TEXT)");

        db.execSQL("CREATE TABLE " + TABLE_CART + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "item_id INTEGER UNIQUE NOT NULL," +
                "name TEXT NOT NULL," +
                "price INTEGER NOT NULL," +
                "qty INTEGER NOT NULL," +
                "emoji TEXT," +
                "image_asset TEXT)");

        db.execSQL("CREATE TABLE " + TABLE_ORDERS + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "order_no TEXT NOT NULL," +
                "customer_name TEXT NOT NULL," +
                "phone TEXT NOT NULL," +
                "address TEXT NOT NULL," +
                "items_summary TEXT NOT NULL," +
                "total_amount INTEGER NOT NULL," +
                "status TEXT NOT NULL," +
                "created_at TEXT NOT NULL)");

        db.execSQL("CREATE TABLE " + TABLE_TIFFINS + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "pass_id TEXT NOT NULL," +
                "plan_name TEXT NOT NULL," +
                "meal_style TEXT NOT NULL," +
                "duration TEXT NOT NULL," +
                "monthly_price INTEGER NOT NULL," +
                "customer_name TEXT NOT NULL," +
                "phone TEXT NOT NULL," +
                "address TEXT NOT NULL," +
                "start_date TEXT NOT NULL," +
                "status TEXT NOT NULL)");

        createUsersTable(db);
        seedMenuItems(db);
    }

    private void createUsersTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_USERS + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "name TEXT NOT NULL," +
                "email TEXT UNIQUE NOT NULL," +
                "phone TEXT NOT NULL," +
                "password_hash TEXT NOT NULL," +
                "address TEXT," +
                "auth_provider TEXT NOT NULL," +
                "created_at TEXT NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 3) {
            createUsersTable(db);
        }
    }

    private void insertMenuSeed(SQLiteDatabase db, String name, String category, String desc, int price, String badge, String emoji, String imageAsset) {
        ContentValues cv = new ContentValues();
        cv.put("name", name);
        cv.put("category", category);
        cv.put("description", desc);
        cv.put("price", price);
        cv.put("badge", badge);
        cv.put("emoji", emoji);
        cv.put("image_asset", imageAsset);
        db.insert(TABLE_MENU, null, cv);
    }

    private void seedMenuItems(SQLiteDatabase db) {
        // Gujarati Thali & Items
        insertMenuSeed(db, "Kathiyawadi Gujarati Thali", "Gujarati Thali", "4 Rotli, 2 Sabji, Dal, Rice, Kadhi, Farsan, Salad & Chaas", 180, "Popular", "🍛", "dailybite.jpg");
        insertMenuSeed(db, "Royal DailyBite Gujarati Thali", "Gujarati Thali", "5 Ghee Rotli, 3 Sabji, Undhiyu, Dal-Rice, Khaman, Sweet & Chaas", 240, "Best Seller", "👑", "royal-gujarati-thali.jpg");
        insertMenuSeed(db, "Surti Undhiyu & Puri", "Gujarati Thali", "Authentic spiced mixed-veg undhiyu served with 5 hot puris", 160, "Signature", "🥘", "surti-undhiyu-puri.jpg");
        insertMenuSeed(db, "Gujarati Dal Dhokli", "Gujarati Thali", "Spiced wheat ribbons simmered in sweet-tangy toor dal with ghee", 120, "", "🍲", "dal-dhokli.jpg");
        insertMenuSeed(db, "Masala Khichdi & Kadhi", "Gujarati Thali", "Desi ghee veg masala khichdi paired with creamy Gujarati kadhi", 130, "", "🍚", "masala-khichdi-kadhi.jpg");
        insertMenuSeed(db, "Sev Tameta & Bajra Rotlo", "Gujarati Thali", "Tangy tomato curry topped with crunchy sev & 2 butter bajra rotlos", 140, "Kathiyawadi", "🌾", "sev-tameta-bajra-rotlo.jpg");
        insertMenuSeed(db, "Methi Thepla & Batata Bhaji", "Gujarati Thali", "4 soft fenugreek theplas with jeera potato bhaji & mango chhundo", 110, "", "🫓", "methi-thepla-batata-bhaji.jpg");
        insertMenuSeed(db, "Khaman Dhokla & Farsan", "Gujarati Thali", "Fluffy tempered khaman dhokla with green chutney & fried chillies", 90, "", "🟡", "khaman-dhokla-farsan.jpg");

        // Punjabi Thali & Items
        insertMenuSeed(db, "Deluxe Punjabi Thali", "Punjabi Thali", "Paneer Sabji, Dal Makhani, 2 Butter Naan, Jeera Rice, Raita & Sweet", 220, "Popular", "🍛", "deluxe-punjabi-thali.jpg");
        insertMenuSeed(db, "Maharaja Paneer Thali", "Punjabi Thali", "2 Paneer Gravies, Dal Tadka, 3 Butter Roti, Pulao, Papad & Gulab Jamun", 280, "Royal", "👑", "maharaja-paneer-thali.jpg");
        insertMenuSeed(db, "Paneer Butter Masala + 2 Naan", "Punjabi Thali", "Velvety tomato-cashew paneer gravy paired with 2 soft butter naans", 190, "Best Seller", "🧈", "paneer-butter-masala.jpg");
        insertMenuSeed(db, "Dal Makhani & Jeera Rice", "Punjabi Thali", "24-hour slow-simmered black lentils with butter & jeera basmati rice", 170, "", "🍲", "dal-makhani-jeera-rice.jpg");
        insertMenuSeed(db, "Amritsari Chole Bhature", "Punjabi Thali", "Spiced Punjabi chickpea masala served with 2 fluffy golden bhaturas", 150, "Hot Pick", "🫓", "amritsari-chole-bhature.jpg");
        insertMenuSeed(db, "Kadai Paneer + 3 Tandoori Roti", "Punjabi Thali", "Cottage cheese & bell peppers in bold kadai masala with tandoori rotis", 200, "", "🌶️", "kadai-paneer-tandoori-roti.jpg");
        insertMenuSeed(db, "Punjabi Rajma Chawal Bowl", "Punjabi Thali", "Homestyle red kidney beans curry over steamed rice with onion salad", 140, "", "🍚", "rajma-chawal-bowl.jpg");
        insertMenuSeed(db, "Veg Hyderabadi Biryani + Raita", "Punjabi Thali", "Aromatic saffron-spiced veg dum biryani served with boondi raita", 180, "Feast", "🍛", "veg-biryani-raita.jpg");

        // South Indian Thali & Items
        insertMenuSeed(db, "Classic South Indian Thali", "South Indian Thali", "Mini Masala Dosa, 2 Idli, Medu Vada, Sambar, 3 Chutneys & Curd Rice", 210, "Popular", "🍱", "classic-south-indian-thali.jpg");
        insertMenuSeed(db, "Mysore Masala Dosa", "South Indian Thali", "Crisp golden dosa smeared with spicy red Mysore chutney & aloo masala", 140, "Spicy", "🥞", "south-indian-dosa.jpg");
        insertMenuSeed(db, "Ghee Paper Roast Dosa", "South Indian Thali", "Extra-crisp pure ghee roasted dosa served with sambar & coconut chutney", 130, "", "🧈", "ghee-paper-roast-dosa.jpg");
        insertMenuSeed(db, "Steamed Idli Sambar (4 Pcs)", "South Indian Thali", "Soft pillowy idlis served with aromatic drumstick sambar & chutneys", 90, "", "⚪", "idli-sambar.jpg");
        insertMenuSeed(db, "Crispy Medu Vada (3 Pcs)", "South Indian Thali", "Crunchy spiced urad dal doughnuts served with sambar & coconut chutney", 100, "Crispy", "🍩", "medu-vada.jpg");
        insertMenuSeed(db, "Onion Tomato Uttapam", "South Indian Thali", "Thick fluffy rice pancake topped with fresh onions, tomatoes & coriander", 120, "", "🍅", "onion-tomato-uttapam.jpg");
        insertMenuSeed(db, "Rava Masala Dosa", "South Indian Thali", "Lacy crispy semolina dosa with cumin, cashews & masala potato filling", 150, "", "✨", "rava-masala-dosa.jpg");
        insertMenuSeed(db, "Curd Rice & Filter Coffee", "South Indian Thali", "Cooling mustard-tempered curd rice paired with strong filter coffee", 110, "", "☕", "curd-rice-filter-coffee.jpg");

        // Fast Food Combos
        insertMenuSeed(db, "Margherita Pizza + Fries + Coke", "Fast Food Combos", "8\" cheesy Margherita pizza, salted French fries & chilled 250ml Coke", 249, "Popular", "🍕", "margherita-pizza-fries-coke-combo.jpg");
        insertMenuSeed(db, "Farmhouse Pizza + Garlic Bread + Drink", "Fast Food Combos", "Loaded veggie pizza, 4 cheese garlic breads & chilled cold drink", 319, "Best Value", "🧀", "farmhouse-pizza-garlic-bread-combo.jpg");
        insertMenuSeed(db, "Crispy Veg Burger + Fries + Coke", "Fast Food Combos", "Crunchy herb-patty burger with peri-peri fries & 250ml cold drink", 179, "Classic", "🍔", "veg-burger-fries-cold-drink-combo.jpg");
        insertMenuSeed(db, "Double Cheese Burger + Nuggets + Coke", "Fast Food Combos", "Double cheese burger, 4 crispy veg nuggets & chilled cold drink", 229, "Hot Pick", "🍟", "double-cheese-burger-combo.jpg");
        insertMenuSeed(db, "Bombay Grill Sandwich + Fries + Coke", "Fast Food Combos", "3-layer cheese veg grilled sandwich, crispy fries & cold drink", 169, "", "🥪", "grilled-sandwich-fries-combo.jpg");
        insertMenuSeed(db, "Paneer Sandwich + Nachos + Ice Tea", "Fast Food Combos", "Tandoori paneer grilled sandwich, cheesy nachos & lemon ice tea", 219, "", "🌮", "paneer-sandwich-nachos-combo.jpg");
        insertMenuSeed(db, "Crispy Paneer Wrap + Fries + Coke", "Fast Food Combos", "Grilled tortilla wrap stuffed with spicy paneer, fries & cold drink", 199, "", "🌯", "paneer-wrap-combo.jpg");
        insertMenuSeed(db, "DailyBite Party Feast Combo", "Fast Food Combos", "1 Medium Pizza + 1 Burger + 1 Sandwich + Large Fries + 2 Cold Drinks", 499, "Party Pack", "🎉", "dailybite-party-feast-combo.jpg");

        // Chinese Items
        insertMenuSeed(db, "Veg Hakka Noodles (Chowmein)", "Chinese", "Smoky wok-tossed chowmein noodles with crunchy cabbage, carrots & soy", 140, "Popular", "🍜", "chinese-noodles.jpg");
        insertMenuSeed(db, "Schezwan Hakka Noodles", "Chinese", "Fiery homemade Schezwan sauce tossed noodles with bell peppers & spring onion", 160, "Spicy", "🌶️", "schezwan-hakka-noodles.jpg");
        insertMenuSeed(db, "Veg Manchurian Dry", "Chinese", "Crispy vegetable balls tossed in garlicky soy-chilli Indo-Chinese glaze", 150, "Must Try", "🥢", "veg-manchurian-dry.jpg");
        insertMenuSeed(db, "Veg Manchurian Gravy + Fried Rice", "Chinese", "Classic hot Manchurian gravy served with aromatic wok-fried rice", 190, "Combo", "🍚", "manchurian-gravy-fried-rice.jpg");
        insertMenuSeed(db, "Chilli Paneer Dry", "Chinese", "Golden cottage cheese cubes tossed with capsicum, green chillies & garlic", 180, "", "🔥", "chilli-paneer-dry.jpg");
        insertMenuSeed(db, "Triple Schezwan Fried Rice", "Chinese", "Schezwan fried rice, crispy noodles & rich Manchurian gravy together", 210, "Feast", "🍲", "triple-schezwan-fried-rice.jpg");
        insertMenuSeed(db, "Crispy Veg Spring Rolls (4 Pcs)", "Chinese", "Golden crunchy rolls stuffed with seasoned noodles & veggies + dip", 130, "", "🥟", "crispy-veg-spring-rolls.jpg");
        insertMenuSeed(db, "Hot Veg Manchow Soup", "Chinese", "Steaming garlic-ginger veg soup topped with crunchy fried noodles", 100, "", "🍵", "hot-veg-manchow-soup.jpg");
    }

    public List<MenuItem> getMenuItems(String categoryFilter, String searchQuery) {
        List<MenuItem> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();

        StringBuilder sql = new StringBuilder("SELECT id, name, category, description, price, badge, emoji, image_asset FROM " + TABLE_MENU + " WHERE 1=1");
        List<String> args = new ArrayList<>();

        if (categoryFilter != null && !categoryFilter.equals("All")) {
            sql.append(" AND category = ?");
            args.add(categoryFilter);
        }
        if (searchQuery != null && !searchQuery.trim().isEmpty()) {
            sql.append(" AND (name LIKE ? OR description LIKE ?)");
            String like = "%" + searchQuery.trim() + "%";
            args.add(like);
            args.add(like);
        }

        Cursor c = db.rawQuery(sql.toString(), args.toArray(new String[0]));
        while (c.moveToNext()) {
            list.add(new MenuItem(
                    c.getInt(0),
                    c.getString(1),
                    c.getString(2),
                    c.getString(3),
                    c.getInt(4),
                    c.getString(5),
                    c.getString(6),
                    c.getString(7)
            ));
        }
        c.close();
        return list;
    }

    public void addToCart(MenuItem item) {
        SQLiteDatabase db = getWritableDatabase();
        Cursor c = db.rawQuery("SELECT qty FROM " + TABLE_CART + " WHERE item_id = ?", new String[]{String.valueOf(item.id)});
        if (c.moveToFirst()) {
            int newQty = c.getInt(0) + 1;
            ContentValues cv = new ContentValues();
            cv.put("qty", newQty);
            db.update(TABLE_CART, cv, "item_id = ?", new String[]{String.valueOf(item.id)});
        } else {
            ContentValues cv = new ContentValues();
            cv.put("item_id", item.id);
            cv.put("name", item.name);
            cv.put("price", item.price);
            cv.put("qty", 1);
            cv.put("emoji", item.emoji);
            cv.put("image_asset", item.imageAsset);
            db.insert(TABLE_CART, null, cv);
        }
        c.close();
    }

    public void updateCartQty(int itemId, int delta) {
        SQLiteDatabase db = getWritableDatabase();
        Cursor c = db.rawQuery("SELECT qty FROM " + TABLE_CART + " WHERE item_id = ?", new String[]{String.valueOf(itemId)});
        if (c.moveToFirst()) {
            int newQty = c.getInt(0) + delta;
            if (newQty <= 0) {
                db.delete(TABLE_CART, "item_id = ?", new String[]{String.valueOf(itemId)});
            } else {
                ContentValues cv = new ContentValues();
                cv.put("qty", newQty);
                db.update(TABLE_CART, cv, "item_id = ?", new String[]{String.valueOf(itemId)});
            }
        }
        c.close();
    }

    public List<CartItem> getCartItems() {
        List<CartItem> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT id, item_id, name, price, qty, emoji, image_asset FROM " + TABLE_CART + " ORDER BY id ASC", null);
        while (c.moveToNext()) {
            list.add(new CartItem(
                    c.getInt(0),
                    c.getInt(1),
                    c.getString(2),
                    c.getInt(3),
                    c.getInt(4),
                    c.getString(5),
                    c.getString(6)
            ));
        }
        c.close();
        return list;
    }

    public int getCartCount() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COALESCE(SUM(qty), 0) FROM " + TABLE_CART, null);
        int count = 0;
        if (c.moveToFirst()) count = c.getInt(0);
        c.close();
        return count;
    }

    public void clearCart() {
        getWritableDatabase().delete(TABLE_CART, null, null);
    }

    public void clearOrders() {
        getWritableDatabase().delete(TABLE_ORDERS, null, null);
    }

    /**
     * Replaces local SQLite menu items with freshly synced items from GitHub menu.json.
     */
    public void replaceMenuItems(List<MenuItem> items) {
        if (items == null || items.isEmpty()) return;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete(TABLE_MENU, null, null);
            for (MenuItem item : items) {
                insertMenuSeed(db, item.name, item.category, item.description,
                        item.price, item.badge, item.emoji, item.imageAsset);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private static final SecureRandom ORDER_RANDOM = new SecureRandom();

    public String placeOrder(String customerName, String phone, String address, List<CartItem> items, int total) {
        long ms = System.currentTimeMillis();
        String orderNo = String.format(Locale.US, "DB%03d%03d", (int) (ms % 1000L), ORDER_RANDOM.nextInt(1000));
        String now = new SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(new Date(ms));

        StringBuilder summary = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            CartItem item = items.get(i);
            summary.append(item.qty).append("x ").append(item.name);
            if (i < items.size() - 1) summary.append(", ");
        }

        ContentValues cv = new ContentValues();
        cv.put("order_no", orderNo);
        cv.put("customer_name", customerName);
        cv.put("phone", phone);
        cv.put("address", address);
        cv.put("items_summary", summary.toString());
        cv.put("total_amount", total);
        cv.put("status", "Auto-Accepted • Preparing (~30 min)");
        cv.put("created_at", now);

        SQLiteDatabase db = getWritableDatabase();
        db.insert(TABLE_ORDERS, null, cv);
        clearCart();
        return orderNo;
    }

    public boolean updateOrderStatusByOrderNo(String orderNo, String newStatus) {
        if (orderNo == null || newStatus == null || orderNo.trim().isEmpty() || newStatus.trim().isEmpty()) {
            return false;
        }
        ContentValues cv = new ContentValues();
        cv.put("status", newStatus.trim());
        int rows = getWritableDatabase().update(
                TABLE_ORDERS,
                cv,
                "order_no = ? AND status != ?",
                new String[]{orderNo.trim(), newStatus.trim()}
        );
        return rows > 0;
    }

    public List<OrderRecord> getAllOrders() {
        List<OrderRecord> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT id, order_no, customer_name, phone, address, items_summary, total_amount, status, created_at FROM " + TABLE_ORDERS + " ORDER BY id DESC", null);
        while (c.moveToNext()) {
            list.add(new OrderRecord(
                    c.getInt(0),
                    c.getString(1),
                    c.getString(2),
                    c.getString(3),
                    c.getString(4),
                    c.getString(5),
                    c.getInt(6),
                    c.getString(7),
                    c.getString(8)
            ));
        }
        c.close();
        return list;
    }

    public String subscribeTiffin(String planName, String mealStyle, String duration, int monthlyPrice,
                                  String customerName, String phone, String address, String startDate) {
        long ms = System.currentTimeMillis();
        String passId = String.format(Locale.US, "DBT%03d%03d", (int) (ms % 1000L), ORDER_RANDOM.nextInt(1000));

        ContentValues cv = new ContentValues();
        cv.put("pass_id", passId);
        cv.put("plan_name", planName);
        cv.put("meal_style", mealStyle);
        cv.put("duration", duration);
        cv.put("monthly_price", monthlyPrice);
        cv.put("customer_name", customerName);
        cv.put("phone", phone);
        cv.put("address", address);
        cv.put("start_date", startDate);
        cv.put("status", "Active Monthly Pass (Auto-Confirmed)");

        getWritableDatabase().insert(TABLE_TIFFINS, null, cv);
        return passId;
    }

    public List<TiffinSubscription> getAllTiffins() {
        List<TiffinSubscription> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT id, pass_id, plan_name, meal_style, duration, monthly_price, customer_name, phone, address, start_date, status FROM " + TABLE_TIFFINS + " ORDER BY id DESC", null);
        while (c.moveToNext()) {
            list.add(new TiffinSubscription(
                    c.getInt(0),
                    c.getString(1),
                    c.getString(2),
                    c.getString(3),
                    c.getString(4),
                    c.getInt(5),
                    c.getString(6),
                    c.getString(7),
                    c.getString(8),
                    c.getString(9),
                    c.getString(10)
            ));
        }
        c.close();
        return list;
    }

    private String sha256(String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest((raw != null ? raw : "").getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format(Locale.US, "%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return raw != null ? raw : "";
        }
    }

    public UserRecord findUserByEmail(String rawEmail) {
        String email = AuthValidator.normalizeEmail(rawEmail);
        if (email.isEmpty()) return null;
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT id, name, email, phone, address, auth_provider FROM " + TABLE_USERS + " WHERE email = ?",
                new String[]{email});
        UserRecord user = null;
        if (c.moveToFirst()) {
            user = new UserRecord(c.getInt(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getString(5));
        }
        c.close();
        return user;
    }

    public UserRecord findUserByEmailAndPhone(String rawEmail, String rawPhone) {
        String email = AuthValidator.normalizeEmail(rawEmail);
        String phone = AuthValidator.normalizeIndianMobile(rawPhone);
        if (email.isEmpty() || phone.isEmpty()) return null;
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT id, name, email, phone, address, auth_provider FROM " + TABLE_USERS + " WHERE email = ? AND phone = ?",
                new String[]{email, phone});
        UserRecord user = null;
        if (c.moveToFirst()) {
            user = new UserRecord(c.getInt(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getString(5));
        }
        c.close();
        return user;
    }

    /**
     * Registers a new DailyBite user. Returns null on success or a human-readable error message.
     */
    public String registerUser(String name, String rawEmail, String rawPhone, String password, String address, String provider) {
        String email = AuthValidator.normalizeEmail(rawEmail);
        String phone = AuthValidator.normalizeIndianMobile(rawPhone);
        if (findUserByEmail(email) != null) {
            return "An account with this email already exists. Please Sign In.";
        }
        String now = new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(new Date());
        ContentValues cv = new ContentValues();
        cv.put("name", name != null ? name.trim() : "");
        cv.put("email", email);
        cv.put("phone", phone);
        cv.put("password_hash", sha256(password));
        cv.put("address", address != null ? address.trim() : "");
        cv.put("auth_provider", provider != null ? provider : "EMAIL");
        cv.put("created_at", now);

        long rowId = getWritableDatabase().insert(TABLE_USERS, null, cv);
        return rowId > 0 ? null : "Could not create account. Please try again.";
    }

    public UserRecord authenticateUser(String rawEmail, String password) {
        String email = AuthValidator.normalizeEmail(rawEmail);
        String hash = sha256(password);
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT id, name, email, phone, address, auth_provider FROM " + TABLE_USERS + " WHERE email = ? AND password_hash = ?",
                new String[]{email, hash});
        UserRecord user = null;
        if (c.moveToFirst()) {
            user = new UserRecord(c.getInt(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getString(5));
        }
        c.close();
        return user;
    }

    public UserRecord upsertGmailUser(String name, String rawEmail, String rawPhone, String address) {
        String email = AuthValidator.normalizeEmail(rawEmail);
        String phone = AuthValidator.normalizeIndianMobile(rawPhone);
        UserRecord existing = findUserByEmail(email);
        if (existing != null) {
            ContentValues cv = new ContentValues();
            cv.put("name", name != null && !name.trim().isEmpty() ? name.trim() : existing.name);
            if (!phone.isEmpty()) cv.put("phone", phone);
            if (address != null && !address.trim().isEmpty()) cv.put("address", address.trim());
            cv.put("auth_provider", "GMAIL");
            getWritableDatabase().update(TABLE_USERS, cv, "email = ?", new String[]{email});
        } else {
            registerUser(name, email, phone, "GMAIL_AUTH_" + System.currentTimeMillis(), address, "GMAIL");
        }
        return findUserByEmail(email);
    }

    public boolean updatePassword(String rawEmail, String newPassword) {
        String email = AuthValidator.normalizeEmail(rawEmail);
        ContentValues cv = new ContentValues();
        cv.put("password_hash", sha256(newPassword));
        return getWritableDatabase().update(TABLE_USERS, cv, "email = ?", new String[]{email}) > 0;
    }

    public String updateUserProfile(String oldRawEmail, String name, String newRawEmail, String rawPhone, String address) {
        String oldEmail = AuthValidator.normalizeEmail(oldRawEmail);
        String newEmail = AuthValidator.normalizeEmail(newRawEmail);
        String phone = AuthValidator.normalizeIndianMobile(rawPhone);
        if (!oldEmail.equals(newEmail) && findUserByEmail(newEmail) != null) {
            return "Another account already uses this email.";
        }
        ContentValues cv = new ContentValues();
        cv.put("name", name != null ? name.trim() : "");
        cv.put("email", newEmail);
        cv.put("phone", phone);
        cv.put("address", address != null ? address.trim() : "");
        int updated = getWritableDatabase().update(TABLE_USERS, cv, "email = ?", new String[]{oldEmail});
        if (updated == 0) {
            registerUser(name, newEmail, phone, "PROFILE_" + System.currentTimeMillis(), address, "EMAIL");
        }
        return null;
    }
}
