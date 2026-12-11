package com.dailybite.admin.fragment;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dailybite.admin.AdminMainActivity;
import com.dailybite.admin.R;
import com.dailybite.admin.adapter.AdminTiffinAdapter;
import com.dailybite.admin.db.AdminDbHelper;

import java.util.List;

public class AdminTiffinsFragment extends Fragment implements AdminRefreshable {

    private AdminDbHelper dbHelper;
    private AdminTiffinAdapter adapter;
    private TextView tvSummary, tvEmpty;
    private String query = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_admin_tiffins, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        dbHelper = ((AdminMainActivity) requireActivity()).getDbHelper();
        tvSummary = view.findViewById(R.id.tvAdmTiffinSummary);
        tvEmpty = view.findViewById(R.id.tvAdminTiffinsEmpty);
        EditText etSearch = view.findViewById(R.id.etAdminSearchTiffins);
        RecyclerView rv = view.findViewById(R.id.rvAdminTiffins);

        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new AdminTiffinAdapter(phone -> {
            if (phone == null || phone.trim().isEmpty()) return;
            try {
                startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.trim())));
            } catch (Exception ignored) {
            }
        });
        rv.setAdapter(adapter);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                query = s != null ? s.toString() : "";
                refreshData();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        refreshData();
    }

    @Override
    public void refreshData() {
        if (!isAdded() || dbHelper == null) return;
        AdminDbHelper.AdminStats stats = dbHelper.getStats();
        tvSummary.setText(stats.totalTiffins + " Active Passes • ₹" + stats.tiffinRevenue + "/mo");

        List<AdminDbHelper.AdminTiffin> tiffins = dbHelper.getTiffins(query);
        adapter.setItems(tiffins);
        tvEmpty.setVisibility(tiffins.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
