package codeworld.web;

import codeworld.gdx.FileExport;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/**
 * Web file export (spec 9.6 S21): workshop files download as Blobs, one anchor click
 * per file. Works offline once the game is loaded.
 */
public final class WebFileExport implements FileExport {

    @JSBody(params = {"name", "text"}, script = "var blob = new Blob([text], {type: 'text/plain;charset=utf-8'});"
            + " var url = URL.createObjectURL(blob);"
            + " var a = document.createElement('a'); a.href = url; a.download = name;"
            + " document.body.appendChild(a); a.click();"
            + " setTimeout(function () { document.body.removeChild(a); URL.revokeObjectURL(url); }, 4000);")
    private static native void download(String name, String text);

    @JSBody(params = {}, script = "return (typeof Blob !== 'undefined' && typeof URL !== 'undefined');")
    private static native boolean supported();

    @JSBody(params = {"message"}, script = "console.warn(message);")
    private static native void warn(String message);

    @Override
    public void saveText(String relativePath, String content) {
        String name = relativePath.replace('/', '_');
        if (supported()) {
            download(name, content);
            return;
        }
        warn("file export is not supported in this browser: " + name);
    }
}
