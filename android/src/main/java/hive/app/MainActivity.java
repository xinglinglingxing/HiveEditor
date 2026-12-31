package hive.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import hive.Core;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class MainActivity extends Activity {
    private static final int OPEN = 1, SAVE = 2;
    private final Map<String, Core.Item> placed = new LinkedHashMap<>();
    private EditText code;
    private TextView status;
    private Grid grid;
    private View tools;
    private String tool = "Block", type = "";
    private boolean editing;

    private class Grid extends View {
        List<Core.Item> items = new ArrayList<>();
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final float z = 32 * getResources().getDisplayMetrics().density;
        float camX, camY, lastX, lastY, downX, downY;

        Grid() { super(MainActivity.this); }

        @Override protected void onDraw(Canvas c) {
            c.drawColor(0xff0c0d11);
            float base = getHeight() - 2 * z + camY;
            p.setColor(0x22ffffff);
            for (float x = -(camX % z); x < getWidth(); x += z) c.drawLine(x, 0, x, getHeight(), p);
            for (float y = base % z; y < getHeight(); y += z) c.drawLine(0, y, getWidth(), y, p);
            p.setColor(0xff333b55);
            c.drawRect(0, base + z, getWidth(), getHeight(), p);
            p.setTextSize(z * .4f);
            for (Core.Item i : items) {
                float x = (float) i.x * z - camX, y = base - (float) i.y * z;
                p.setColor(Core.color(i));
                switch (i.kind) {
                    case "Event": c.drawRect(x, 0, x + 3, getHeight(), p); break;
                    case "Spike":
                        Path s = new Path();
                        s.moveTo(x, y + z); s.lineTo(x + z / 2, y); s.lineTo(x + z, y + z); s.close();
                        c.drawPath(s, p); break;
                    case "Saw": case "Coin": case "Orb": c.drawCircle(x + z / 2, y + z / 2, z * .4f, p); break;
                    case "Pad": c.drawRect(x, y + z * .75f, x + z, y + z, p); break;
                    case "Portal": c.drawOval(x + z * .1f, y - z / 2, x + z * .9f, y + z, p); break;
                    case "Text": c.drawText(i.type, x, y + z / 2, p); break;
                    default: c.drawRect(x + 1, y + 1, x + z - 1, y + z - 1, p);
                }
            }
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            float x = e.getX(), y = e.getY();
            if (e.getAction() == MotionEvent.ACTION_DOWN) { downX = x; downY = y; }
            else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                camX = Math.max(0, camX - (x - lastX));
                camY = Math.max(0, camY + (y - lastY));
                invalidate();
            } else if (e.getAction() == MotionEvent.ACTION_UP && editing && Math.hypot(x - downX, y - downY) < z / 3) {
                int gx = (int) ((x + camX) / z);
                int gy = (int) Math.ceil((getHeight() - 2 * z + camY - y) / z);
                if (gy >= 0) {
                    String k = gx + "," + gy;
                    if (tool.equals("Apagar")) placed.remove(k);
                    else placed.put(k, new Core.Item(tool, gx, gy, type, 0));
                    items = new ArrayList<>(placed.values());
                    invalidate();
                }
            }
            lastX = x; lastY = y;
            return true;
        }
    }

    private LinearLayout row(LinearLayout parent) {
        HorizontalScrollView s = new HorizontalScrollView(this);
        LinearLayout l = new LinearLayout(this);
        s.addView(l);
        parent.addView(s);
        return l;
    }

    private void button(LinearLayout l, String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(v -> action.run());
        l.addView(b);
    }

    private void show(boolean canvas, boolean edit) {
        editing = edit;
        code.setVisibility(canvas ? View.GONE : View.VISIBLE);
        grid.setVisibility(canvas ? View.VISIBLE : View.GONE);
        tools.setVisibility(edit ? View.VISIBLE : View.GONE);
    }

    private void confirm(String message, Runnable yes) {
        new AlertDialog.Builder(this).setMessage(message)
                .setPositiveButton("Sim", (d, w) -> yes.run()).setNegativeButton("Não", null).show();
    }

    private void select(String name) {
        tool = name;
        type = Core.defaultType(name);
        status.setText("Ferramenta: " + name);
        if (!Core.typed(name)) return;
        EditText in = new EditText(this);
        in.setText(type);
        new AlertDialog.Builder(this).setTitle("Tipo de " + name).setView(in)
                .setPositiveButton("OK", (d, w) -> type = in.getText().toString()).show();
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);

        LinearLayout bar = row(root);
        button(bar, "Código", () -> show(false, false));
        button(bar, "Editor", () -> {
            show(true, true);
            grid.items = new ArrayList<>(placed.values());
            grid.invalidate();
        });
        button(bar, "▶ Preview", () -> {
            Core.Result r = Core.run(code.getText().toString());
            show(true, false);
            grid.items = r.items;
            grid.camX = grid.camY = 0;
            grid.invalidate();
            status.setText(r.error.isEmpty() ? r.items.size() + " itens (aproximado)" : "Erro: " + r.error);
        });
        button(bar, "Abrir", () -> confirm("Substituir o código atual por um arquivo?",
                () -> pick(Intent.ACTION_OPEN_DOCUMENT, OPEN)));
        button(bar, "Salvar", () -> pick(Intent.ACTION_CREATE_DOCUMENT, SAVE));

        LinearLayout t = row(root);
        tools = (View) t.getParent();
        for (String n : Core.TOOLS) button(t, n, () -> select(n));
        button(t, "Apagar", () -> select("Apagar"));
        button(t, "Limpar", () -> confirm("Apagar o desenho?", () -> {
            placed.clear();
            grid.items = new ArrayList<>();
            grid.invalidate();
        }));
        button(t, "Gerar código", () -> confirm("Substituir o código atual?", () -> {
            code.setText(Core.generate("meu-nivel", placed.values()));
            show(false, false);
        }));

        status = new TextView(this);
        root.addView(status);
        code = new EditText(this);
        code.setTypeface(Typeface.MONOSPACE);
        code.setGravity(Gravity.TOP);
        code.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        code.setText(getPreferences(MODE_PRIVATE).getString("code", Core.template()));
        root.addView(code, new LinearLayout.LayoutParams(-1, 0, 1));
        grid = new Grid();
        root.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        show(false, false);
    }

    @Override protected void onPause() {
        super.onPause();
        getPreferences(MODE_PRIVATE).edit().putString("code", code.getText().toString()).apply();
    }

    private void pick(String action, int request) {
        Intent i = new Intent(action).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        if (request == SAVE) i.putExtra(Intent.EXTRA_TITLE, "meu-nivel.hive");
        startActivityForResult(i, request);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (result != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        try {
            if (request == SAVE) {
                try (OutputStream o = getContentResolver().openOutputStream(uri, "wt")) {
                    o.write(code.getText().toString().getBytes(StandardCharsets.UTF_8));
                }
                status.setText("Salvo");
            } else {
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    ByteArrayOutputStream b = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
                    code.setText(new String(b.toByteArray(), StandardCharsets.UTF_8));
                    show(false, false);
                }
            }
        } catch (IOException e) {
            status.setText("Erro: " + e.getMessage());
        }
    }
}
