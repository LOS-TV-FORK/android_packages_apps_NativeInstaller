package org.los.tv.installer;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Disk picker, AFTER the full scan: every disk with its size and the
 * systems found inside. Disks below the minimum are not offered (the
 * system cannot fit there anyway).
 */
public class DiskActivity extends Activity {
    public static final String EXTRA_DISK = "disk";
    static final long MIN_DISK_MB = 5120;

    private static class Disk {
        String dev;
        long sizeMb;
        int parts;
        final List<String> oses = new ArrayList<>();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.screen_list);
        ((TextView) findViewById(R.id.title)).setText(R.string.disk_title);

        LinearLayout list = findViewById(R.id.list);
        java.util.ArrayList<String> lines =
                getIntent().getStringArrayListExtra(ScanActivity.EXTRA_SCAN);
        java.util.ArrayList<String> oses =
                getIntent().getStringArrayListExtra(ScanActivity.EXTRA_OS);
        Map<String, Disk> disks = parse(lines);
        attachOs(disks, oses);

        boolean first = true;
        int shown = 0;
        for (Disk d : disks.values()) {
            if (d.sizeMb < MIN_DISK_MB) {
                continue;
            }
            shown++;
            StringBuilder row = new StringBuilder();
            row.append(shortName(d.dev)).append("  ").append(gb(d.sizeMb));
            for (String o : d.oses) {
                row.append("  [").append(o).append("]");
            }
            Button b = MainActivity.rowButton(this, row.toString());
            final String dev = d.dev;
            b.setOnClickListener(v -> {
                Intent i = new Intent(this, ModeActivity.class);
                i.putExtra(EXTRA_DISK, dev);
                if (lines != null) {
                    i.putStringArrayListExtra(ScanActivity.EXTRA_SCAN,
                            new ArrayList<>(lines));
                }
                if (oses != null) {
                    i.putStringArrayListExtra(ScanActivity.EXTRA_OS,
                            new ArrayList<>(oses));
                }
                startActivity(i);
            });
            list.addView(b, Ui.rowParams(this));
            if (first) {
                b.requestFocus();
                first = false;
            }
        }
        if (shown == 0) {
            TextView t = new TextView(this);
            t.setText(R.string.disk_empty);
            t.setTextSize(20);
            list.addView(t, Ui.rowParams(this));
        }
    }

    private static Map<String, Disk> parse(List<String> lines) {
        Map<String, Disk> out = new LinkedHashMap<>();
        if (lines == null) {
            return out;
        }
        for (String line : lines) {
            String[] f = line.split("\\s+");
            if (f.length < 2) {
                continue;
            }
            if ("DISK".equals(f[0]) && f.length >= 3) {
                Disk d = out.get(f[1]);
                if (d == null) {
                    d = new Disk();
                    d.dev = f[1];
                    out.put(f[1], d);
                }
                try {
                    d.sizeMb = Long.parseLong(f[2]);
                } catch (NumberFormatException ignored) {
                }
            } else if ("PART".equals(f[0]) && f.length >= 2) {
                String disk = diskOf(f[1]);
                if (disk == null) {
                    continue;
                }
                Disk d = out.get(disk);
                if (d == null) {
                    d = new Disk();
                    d.dev = disk;
                    out.put(disk, d);
                }
                d.parts++;
            }
        }
        return out;
    }

    private static void attachOs(Map<String, Disk> disks, List<String> oses) {
        if (oses == null) {
            return;
        }
        for (String o : oses) {
            String[] f = o.split("\\|", -1);
            if (f.length < 4) {
                continue;
            }
            String disk = diskOf(f[3]);
            Disk d = disks.get(disk);
            if (d != null && f.length >= 2 && !f[1].isEmpty()
                    && !d.oses.contains(f[1])) {
                d.oses.add(f[1]);
            }
        }
    }

    /** Disk node owning a partition node, or null. */
    static String diskOf(String part) {
        if (part == null || !part.startsWith("/dev/block/")) {
            return null;
        }
        String base = part.substring("/dev/block/".length());
        // Strip trailing [p]digits: sda1 -> sda, nvme0n1p2 -> nvme0n1.
        String disk = base.replaceFirst("p?\\d+$", "");
        if (disk.isEmpty() || disk.equals(base)) {
            return null;
        }
        return "/dev/block/" + disk;
    }

    private static String shortName(String dev) {
        return dev.replace("/dev/block/", "");
    }

    private static String gb(long mb) {
        if (mb >= 1024) {
            long g = mb / 1024;
            long rest = (mb % 1024) / 100;
            return rest > 0 ? g + "." + rest + "G" : g + "G";
        }
        return mb + "M";
    }
}
