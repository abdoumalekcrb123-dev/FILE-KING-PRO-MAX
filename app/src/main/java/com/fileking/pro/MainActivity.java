package com.fileking.pro;

import android.app.*;
import android.os.*;
import android.content.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import androidx.documentfile.provider.DocumentFile;
import java.io.*;
import java.util.zip.*;

public class MainActivity extends Activity {

    private LinearLayout layout;
    private DocumentFile currentFolder;
    private static final int PICK_FOLDER = 100;
    private static final int PICK_ZIP = 101;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(0xFF090D18);
        getWindow().setNavigationBarColor(0xFF090D18);

        layout = new LinearLayout(this);
        layout.setOrientation(1);
        layout.setPadding(16,16,16,16);
        layout.setBackgroundColor(0xFF090D18);

        setContentView(layout);

        TextView title = new TextView(this);
        title.setText("FILE KING PRO");
        title.setTextSize(25);
        title.setTextColor(0xFF39D5FF);
        title.setPadding(0,10,0,20);
        layout.addView(title);

        Button choose = new Button(this);
        choose.setText("اختيار مجلد التخزين");
        layout.addView(choose);

        choose.setOnClickListener(v -> chooseFolder());

        Button extract = new Button(this);
        extract.setText("استخراج ملف ZIP");
        layout.addView(extract);
        extract.setOnClickListener(v -> chooseZip());

        Button create = new Button(this);
        create.setText("إنشاء مجلد");
        layout.addView(create);
        create.setOnClickListener(v -> createFolder());

        Button zip = new Button(this);
        zip.setText("ضغط محتويات المجلد ZIP");
        layout.addView(zip);
        zip.setOnClickListener(v -> compressFolder());

    }

    private void chooseFolder() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        startActivityForResult(intent, PICK_FOLDER);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode,resultCode,data);

        if(resultCode != RESULT_OK || data == null) return;

        Uri uri = data.getData();

        if(requestCode == PICK_FOLDER) {
            getContentResolver().takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION |
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            );

            currentFolder = DocumentFile.fromTreeUri(this,uri);
            showFiles();
        }

        if(requestCode == PICK_ZIP) {
            extractZip(uri);
        }
    }

    private void showFiles() {
        if(currentFolder == null) return;

        layout.removeViews(4, layout.getChildCount()-4);

        TextView path = new TextView(this);
        path.setText("المجلد الحالي: " + currentFolder.getName());
        path.setTextColor(0xFFFFFFFF);
        layout.addView(path);

        for(DocumentFile file : currentFolder.listFiles()) {
            Button item = new Button(this);
            item.setText((file.isDirectory() ? "📁 " : "📄 ") + file.getName());
            layout.addView(item);

            item.setOnClickListener(v -> {
                if(file.isDirectory()) {
                    currentFolder = file;
                    showFiles();
                } else {
                    openFile(file);
                }
            });

            item.setOnLongClickListener(v -> {
                showFileOptions(file);
                return true;
            });
        }
    }

    private void createFolder() {
        if(currentFolder == null) {
            toast("اختر مجلد التخزين أولاً");
            return;
        }

        EditText input = new EditText(this);

        new AlertDialog.Builder(this)
            .setTitle("اسم المجلد")
            .setView(input)
            .setPositiveButton("إنشاء",(d,w) -> {
                String name = input.getText().toString().trim();
                if(!name.isEmpty()) {
                    currentFolder.createDirectory(name);
                    showFiles();
                }
            })
            .setNegativeButton("إلغاء",null)
            .show();
    }

    private void showFileOptions(DocumentFile file) {
        String[] options = {"إعادة تسمية","حذف"};

        new AlertDialog.Builder(this)
            .setTitle(file.getName())
            .setItems(options,(d,which) -> {
                if(which == 0) renameFile(file);
                if(which == 1) {
                    file.delete();
                    showFiles();
                }
            }).show();
    }

    private void renameFile(DocumentFile file) {
        EditText input = new EditText(this);
        input.setText(file.getName());

        new AlertDialog.Builder(this)
            .setTitle("إعادة التسمية")
            .setView(input)
            .setPositiveButton("حفظ",(d,w) -> {
                String name = input.getText().toString().trim();
                if(!name.isEmpty()) {
                    file.renameTo(name);
                    showFiles();
                }
            })
            .setNegativeButton("إلغاء",null)
            .show();
    }

    private void openFile(DocumentFile file) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(file.getUri(),"*/*");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        } catch(Exception e) {
            toast("لا يوجد تطبيق لفتح هذا الملف");
        }
    }

    private void chooseZip() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("application/zip");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent,PICK_ZIP);
    }

    private void extractZip(Uri uri) {
        if(currentFolder == null) {
            toast("اختر مجلد التخزين أولاً");
            return;
        }

        try {
            InputStream input = getContentResolver().openInputStream(uri);
            ZipInputStream zip = new ZipInputStream(input);
            ZipEntry entry;

            DocumentFile download = currentFolder.findFile("Download");
            if(download == null)
                download = currentFolder.createDirectory("Download");

            byte[] buffer = new byte[8192];

            while((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();

                if(name.contains("..") || name.startsWith("/")) continue;

                if(entry.isDirectory()) {
                    download.createDirectory(name);
                } else {
                    DocumentFile output = download.createFile(
                        "application/octet-stream",
                        name
                    );

                    if(output != null) {
                        OutputStream out = getContentResolver()
                            .openOutputStream(output.getUri());

                        int length;
                        while((length = zip.read(buffer)) > 0)
                            out.write(buffer,0,length);

                        out.close();
                    }
                }
            }

            zip.close();
            toast("تم استخراج الملفات في Download");
            showFiles();

        } catch(Exception e) {
            toast("حدث خطأ أثناء استخراج ZIP");
        }
    }

    private void compressFolder() {
        if(currentFolder == null) {
            toast("اختر مجلد التخزين أولاً");
            return;
        }

        EditText input = new EditText(this);
        input.setHint("اسم ملف ZIP");

        new AlertDialog.Builder(this)
            .setTitle("إنشاء ملف مضغوط")
            .setView(input)
            .setPositiveButton("ضغط",(d,w) -> {
                String name = input.getText().toString().trim();
                if(name.isEmpty()) name = "Archive";

                try {
                    DocumentFile output = currentFolder.createFile(
                        "application/zip",
                        name + ".zip"
                    );

                    OutputStream out = getContentResolver()
                        .openOutputStream(output.getUri());

                    ZipOutputStream zip = new ZipOutputStream(out);

                    for(DocumentFile file : currentFolder.listFiles()) {
                        if(file.equals(output)) continue;
                        addToZip(file,file.getName(),zip);
                    }

                    zip.close();
                    toast("تم إنشاء ملف ZIP");
                    showFiles();

                } catch(Exception e) {
                    toast("فشل ضغط الملفات");
                }
            })
            .setNegativeButton("إلغاء",null)
            .show();
    }

    private void addToZip(DocumentFile file,String name,ZipOutputStream zip)
        throws Exception {

        if(file.isDirectory()) {
            for(DocumentFile child : file.listFiles()) {
                addToZip(child,name+"/"+child.getName(),zip);
            }
        } else {
            zip.putNextEntry(new ZipEntry(name));

            InputStream in = getContentResolver()
                .openInputStream(file.getUri());

            byte[] buffer = new byte[8192];
            int length;

            while((length = in.read(buffer)) > 0)
                zip.write(buffer,0,length);

            in.close();
            zip.closeEntry();
        }
    }

    private void toast(String message) {
        Toast.makeText(this,message,Toast.LENGTH_SHORT).show();
    }
        }
