package com.dailybite.rajkot.fragment;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dailybite.rajkot.MainActivity;
import com.dailybite.rajkot.R;
import com.dailybite.rajkot.adapter.MenuAdapter;
import com.dailybite.rajkot.db.DailyBiteDbHelper;
import com.dailybite.rajkot.util.AssetImageLoader;
import com.dailybite.rajkot.util.MenuRefreshable;
import com.google.android.material.chip.ChipGroup;

public class MenuFragment extends Fragment implements MenuRefreshable {

    private Runnable reloadMenu;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_menu, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        MainActivity activity = (MainActivity) requireActivity();

        ImageView ivHero = view.findViewById(R.id.ivHeroThali);
        AssetImageLoader.load(requireContext(), ivHero, "dailybite.jpg");

        TextView btnHeroTiffins = view.findViewById(R.id.btnHeroTiffins);
        btnHeroTiffins.setOnClickListener(v -> activity.switchToTiffinsTab());

        reloadMenu = bindMenuSection(this, activity, view, true);
    }

    @Override
    public void refreshMenu() {
        if (reloadMenu != null && isAdded()) {
            reloadMenu.run();
        }
    }

    /**
     * Binds search, category chips, and MenuAdapter RecyclerView on any screen
     * hosting the menu section (both HomeFragment and MenuFragment).
     */
    public static Runnable bindMenuSection(
            @NonNull Fragment fragment,
            @NonNull MainActivity activity,
            @NonNull View root,
            boolean nestedScrollingEnabled) {
        DailyBiteDbHelper dbHelper = activity.getDbHelper();
        final String[] state = {"Gujarati Thali", ""};

        RecyclerView rvMenu = root.findViewById(R.id.rvMenu);
        rvMenu.setLayoutManager(new LinearLayoutManager(fragment.requireContext()));
        rvMenu.setNestedScrollingEnabled(nestedScrollingEnabled);

        MenuAdapter adapter = new MenuAdapter(item -> {
            dbHelper.addToCart(item);
            activity.refreshCartBadge();
            Toast.makeText(fragment.requireContext(), "✅ " + item.name + " added to cart", Toast.LENGTH_SHORT).show();
        });
        rvMenu.setAdapter(adapter);

        Runnable reload = () -> {
            String activeCategory = state[1].trim().isEmpty() ? state[0] : "All";
            adapter.setItems(dbHelper.getMenuItems(activeCategory, state[1]));
        };

        ChipGroup chipGroup = root.findViewById(R.id.chipGroupCategories);
        chipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chipPunjabi) {
                state[0] = "Punjabi Thali";
            } else if (id == R.id.chipSouth) {
                state[0] = "South Indian Thali";
            } else if (id == R.id.chipCombos) {
                state[0] = "Fast Food Combos";
            } else if (id == R.id.chipChinese) {
                state[0] = "Chinese";
            } else {
                state[0] = "Gujarati Thali";
            }
            reload.run();
        });

        EditText etSearch = root.findViewById(R.id.etSearchMenu);
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                state[1] = s.toString();
                reload.run();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        reload.run();
        return reload;
    }
}
