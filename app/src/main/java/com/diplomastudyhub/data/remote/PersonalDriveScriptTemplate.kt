package com.diplomastudyhub.data.remote

import com.diplomastudyhub.core.model.DocumentFormat

/**
 * Provides structured folder-path formatting and a 100% free Google Apps Script (`script.google.com`)
 * template so Super Admin (`echo.cloud76@gmail.com`) can optionally save all Staff & Admin uploads
 * directly into their personal Google Drive without ever opening Google Cloud Console or setting up billing.
 */
object PersonalDriveScriptTemplate {
    const val APPS_SCRIPT_START_URL = "https://script.google.com/home/start"
    const val FIRESTORE_VAULT_PREFIX = "firestore:"
    const val APPS_SCRIPT_DRIVE_PREFIX = "gdrive_script:"

    private fun sanitizeSegment(raw: String): String =
        raw.trim()
            .replace(Regex("[/\\\\:*?\"<>|]"), "_")
            .replace(Regex("\\s+"), " ")
            .take(64)
            .trim()

    fun buildStructuredFolderPath(
        stateName: String = "",
        boardName: String = "",
        collegeName: String = "",
        branchName: String,
        semester: Int,
        subjectName: String = "",
        category: String = "",
    ): String {
        val segments = buildList {
            add(DocumentFormat.APP_DRIVE_ROOT_FOLDER)
            sanitizeSegment(stateName).takeIf { it.isNotBlank() }?.let { add(it) }
            sanitizeSegment(boardName).takeIf { it.isNotBlank() }?.let { add(it) }
            sanitizeSegment(collegeName).takeIf { it.isNotBlank() }?.let { add(it) }
            add(sanitizeSegment(branchName).ifBlank { "General Branch" })
            add("Semester ${semester.coerceIn(1, 8)}")
            sanitizeSegment(subjectName).takeIf { it.isNotBlank() }?.let { add(it) }
            sanitizeSegment(category).takeIf { it.isNotBlank() }?.let { add(it) }
        }
        return segments.joinToString(" / ")
    }

    fun isAppsScriptUrl(url: String): Boolean {
        val clean = url.trim().lowercase()
        return clean.startsWith("https://script.google.com/macros/s/")
    }

    /**
     * Ready-to-paste Google Apps Script (`Code.gs`) for 100% free Personal Google Drive storage.
     * No Google Cloud Console, OAuth client, or billing account required.
     */
    val APPS_SCRIPT_CODE: String = """
// Diploma Study Hub — Free Personal Google Drive Relay (No Google Cloud Console needed)
// 1. Sign in at https://script.google.com with ${DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL}
// 2. Click "New project", replace Code.gs with this script, and click Save.
// 3. Click Deploy -> New deployment -> Web app:
//    - Execute as: Me (${DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL})
//    - Who has access: Anyone
// 4. Copy the Web app URL (https://script.google.com/macros/s/.../exec) and paste it in Admin Settings.

var LOCKED_EMAIL = '${DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL}';
var ROOT_FOLDER_NAME = '${DocumentFormat.APP_DRIVE_ROOT_FOLDER}';

function jsonOut(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}

function getOrCreateChildFolder(parent, name) {
  var safe = String(name || 'General').replace(/[\/\\:*?"<>|]/g, '_').trim().substring(0, 64) || 'General';
  var it = parent.getFoldersByName(safe);
  return it.hasNext() ? it.next() : parent.createFolder(safe);
}

function getOrCreateRootFolder() {
  var it = DriveApp.getFoldersByName(ROOT_FOLDER_NAME);
  return it.hasNext() ? it.next() : DriveApp.createFolder(ROOT_FOLDER_NAME);
}

function isInsideRootFolder(file, rootId) {
  var stack = [];
  var parents = file.getParents();
  while (parents.hasNext()) stack.push(parents.next());
  var hops = 0;
  while (stack.length > 0 && hops < 40) {
    hops++;
    var folder = stack.pop();
    if (folder.getId() === rootId) return true;
    var up = folder.getParents();
    while (up.hasNext()) stack.push(up.next());
  }
  return false;
}

function doGet(e) {
  var owner = (Session.getEffectiveUser().getEmail() || '').toLowerCase();
  var action = (e && e.parameter && e.parameter.action) ? String(e.parameter.action) : 'status';
  var root = getOrCreateRootFolder();

  if (action === 'download') {
    var fileId = String((e.parameter && e.parameter.fileId) || '').replace(/^gdrive_script:/, '').trim();
    if (!fileId) return jsonOut({ ok: false, error: 'Missing fileId.' });
    try {
      var file = DriveApp.getFileById(fileId);
      if (!isInsideRootFolder(file, root.getId())) {
        return jsonOut({ ok: false, error: 'Access denied outside ' + ROOT_FOLDER_NAME + '.' });
      }
      var blob = file.getBlob();
      return jsonOut({
        ok: true,
        fileName: file.getName(),
        mimeType: blob.getContentType() || 'application/pdf',
        fileBase64: Utilities.base64Encode(blob.getBytes())
      });
    } catch (err) {
      return jsonOut({ ok: false, error: 'Document not found: ' + err.message });
    }
  }

  return jsonOut({
    ok: true,
    connected: owner === LOCKED_EMAIL,
    expectedAdminEmail: LOCKED_EMAIL,
    linkedEmail: owner,
    matchesExpectedAdmin: owner === LOCKED_EMAIL,
    rootFolderName: ROOT_FOLDER_NAME,
    message: owner === LOCKED_EMAIL
      ? 'Personal Google Drive linked (' + owner + ' -> ' + ROOT_FOLDER_NAME + ').'
      : 'Deploy this script while signed in as ' + LOCKED_EMAIL + ' (currently ' + owner + ').'
  });
}

function doPost(e) {
  var owner = (Session.getEffectiveUser().getEmail() || '').toLowerCase();
  if (owner !== LOCKED_EMAIL) {
    return jsonOut({ ok: false, error: 'Script must be deployed as ' + LOCKED_EMAIL + '.' });
  }
  try {
    var body = JSON.parse((e && e.postData && e.postData.contents) || '{}');
    var root = getOrCreateRootFolder();

    if (body.action === 'delete') {
      var delId = String(body.fileId || '').replace(/^gdrive_script:/, '').trim();
      if (delId) {
        var target = DriveApp.getFileById(delId);
        if (isInsideRootFolder(target, root.getId())) {
          target.setTrashed(true);
        }
      }
      return jsonOut({ ok: true, message: 'Removed from Drive.' });
    }

    var segments = Array.isArray(body.folderSegments) ? body.folderSegments : [];
    var folder = root;
    var pathParts = [ROOT_FOLDER_NAME];
    for (var i = 0; i < segments.length; i++) {
      var seg = String(segments[i] || '').trim();
      if (seg && seg.toLowerCase() !== ROOT_FOLDER_NAME.toLowerCase()) {
        folder = getOrCreateChildFolder(folder, seg);
        pathParts.push(folder.getName());
      }
    }

    var bytes = Utilities.base64Decode(String(body.fileBase64 || ''));
    var fileName = String(body.fileName || 'document.pdf').replace(/[\/\\:*?"<>|]/g, '_');
    var mimeType = String(body.mimeType || 'application/pdf');
    var blob = Utilities.newBlob(bytes, mimeType, fileName);
    var created = folder.createFile(blob);
    try {
      created.setSharing(DriveApp.Access.PRIVATE, DriveApp.Permission.NONE);
    } catch (_) {}

    return jsonOut({
      ok: true,
      driveFileId: 'gdrive_script:' + created.getId(),
      folderPath: pathParts.join(' / '),
      driveOwnerEmail: owner,
      fileName: created.getName(),
      mimeType: mimeType,
      fileSizeBytes: created.getSize(),
      message: 'Saved structure-wise to ' + owner + ' Google Drive.'
    });
  } catch (err) {
    return jsonOut({ ok: false, error: 'Drive upload failed: ' + err.message });
  }
}
""".trimIndent()
}
