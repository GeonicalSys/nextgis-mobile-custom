package com.nextgis.mobile.reliability;

import android.accounts.Account;
import android.accounts.AccountManager;
import android.app.DatePickerDialog;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.view.View;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.work.WorkManager;
import com.nextgis.maplib.datasource.*;
import com.nextgis.maplib.datasource.ngw.Connection;
import com.nextgis.maplib.map.*;
import com.nextgis.maplib.util.*;
import com.nextgis.maplibui.GISApplication;
import com.nextgis.maplibui.activity.FormBuilderModifyAttributesActivity;
import com.nextgis.maplibui.activity.ModifyAttributesActivity;
import com.nextgis.maplibui.api.IControl;
import com.nextgis.maplibui.mapui.LocalChangesWorker;
import com.nextgis.maplibui.mapui.NGWVectorLayerUI;
import com.nextgis.maplibui.util.CollectorProjectRegistry;
import com.nextgis.maplibui.util.ConstantsUI;
import com.nextgis.maplibui.util.FeatureFormDraftStore;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Real saved line, SQLite outbox, disabled account schedule and loopback NGW HTTP only. */
@RunWith(AndroidJUnit4.class)
public class LocalChangesUploadTest {
    private EmulatorNetworkFixture network;
    @Before public void connectedFixture() throws Exception {
        network = new EmulatorNetworkFixture(InstrumentationRegistry.getInstrumentation().getTargetContext()); network.connected(true);
    }
    @After public void restoreConnectivity() throws Exception { if (network != null) network.close(); }
    static class Endpoint implements AutoCloseable {
        final ServerSocket server = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"));
        final List<String> mutations = new CopyOnWriteArrayList<>();
        volatile int status = 200;
        volatile Throwable error;
        volatile boolean holdRead = false;
        volatile boolean dropCreationResponse = false, serveFeatures = false;
        volatile String allocationBody;
        volatile boolean txMode, dropTransactionCommitResponse, transactionNotCommitted;
        final java.util.concurrent.atomic.AtomicInteger unavailableTransactionResults = new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.atomic.AtomicInteger transactionAllocations = new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.atomic.AtomicInteger transactionStages = new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.atomic.AtomicInteger transactionCommits = new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.atomic.AtomicInteger transactionResultReads = new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.atomic.AtomicInteger featureWrites = new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.atomic.AtomicInteger plainFeaturePosts = new java.util.concurrent.atomic.AtomicInteger();
        final List<String> transactionRequests = new CopyOnWriteArrayList<>();
        final java.util.Map<Integer,JSONObject> stagedTransactions = new ConcurrentHashMap<>();
        volatile JSONObject stagedOperation;
        volatile String creationReply;
        volatile String serverFilledName;
        volatile String resourceMetadata;
        final java.util.concurrent.atomic.AtomicInteger resourceReads = new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.atomic.AtomicInteger versionReads = new java.util.concurrent.atomic.AtomicInteger();
        final java.util.Map<Integer,String> remoteFeatures = new ConcurrentHashMap<>();
        final CountDownLatch readEntered = new CountDownLatch(1), releaseRead = new CountDownLatch(1);
        final java.util.concurrent.atomic.AtomicInteger remoteId = new java.util.concurrent.atomic.AtomicInteger(42);
        // Synthetic field_points resource. Keep the server alive across saved-layer reloads.
        volatile boolean rejectFirstPoint;
        final java.util.concurrent.atomic.AtomicInteger denials = new java.util.concurrent.atomic.AtomicInteger();
        volatile boolean points, partial, cutFile, losePhotoAck, missingPhotoList, largeLayer;
        final java.util.concurrent.atomic.AtomicInteger spatialRequests = new java.util.concurrent.atomic.AtomicInteger();
        volatile int stopAfterAssociations = Integer.MAX_VALUE;
        final Map<Integer, byte[]> photos = new ConcurrentHashMap<>();
        final Map<Integer, JSONObject> photoInfo = new ConcurrentHashMap<>();
        int associations;
        byte[] uploaded;

        boolean photoRequest(Socket socket, String request, byte[] body) throws Exception {
            String path = URI.create(request.split(" ",3)[1]).getPath();
            boolean create = request.startsWith("POST ");
            if (path.equals("/api/component/file_upload/")) {
                // An older server refuses TUS and the real client falls back to multipart.
                respond(socket, 405, new byte[0]);
                return true;
            }
            if (path.equals("/api/component/file_upload/upload")) {
                if (cutFile || associations >= stopAfterAssociations) return true;
                String envelope = new String(body, StandardCharsets.ISO_8859_1);
                int begin = envelope.indexOf("\r\n\r\n"), end = envelope.lastIndexOf("\r\n--**nextgis**--");
                assertTrue(begin > 0 && end > begin + 4);
                uploaded = Arrays.copyOfRange(body, begin + 4, end);
                JSONObject upload = new JSONObject().put("id","transfer").put("size",uploaded.length)
                        .put("mime_type","image/jpeg");
                respond(socket,200,new JSONObject().put("upload_meta",new JSONArray().put(upload))
                        .toString().getBytes(StandardCharsets.UTF_8));
                return true;
            }
            java.util.regex.Matcher match = java.util.regex.Pattern.compile(
                    "/api/resource/1329/feature/(\\d+)/attachment/(?:(\\d+)/download)?").matcher(path);
            if (!match.matches()) return false;
            int parent = Integer.parseInt(match.group(1)), id = parent + 100;
            assertTrue(remoteFeatures.containsKey(parent));
            if (create) {
                associations++;
                JSONObject data = new JSONObject(new String(body,StandardCharsets.UTF_8));
                assertEquals("transfer",data.getJSONObject("file_upload").getString("id"));
                assertNotNull(uploaded);
                photos.put(parent, uploaded);
                JSONObject info = new JSONObject().put("id",id).put("name",data.getString("name"))
                        .put("description",data.optString("description","")).put("size",uploaded.length);
                photoInfo.put(parent,info);
                if (!losePhotoAck) respond(socket,201,info.toString().getBytes(StandardCharsets.UTF_8));
            } else if (match.group(2) != null) {
                assertEquals(id,Integer.parseInt(match.group(2)));
                respond(socket,200,photos.get(parent));
            } else {
                JSONArray items = new JSONArray();
                if (!missingPhotoList && photoInfo.containsKey(parent)) items.put(photoInfo.get(parent));
                respond(socket,200,items.toString().getBytes(StandardCharsets.UTF_8));
            }
            return true;
        }
        private static void respond(Socket socket,int status,byte[] bytes) throws IOException {
            OutputStream output = socket.getOutputStream();
            output.write(("HTTP/1.1 " + status + " Result\r\nContent-Type: application/octet-stream\r\nContent-Length: "
                    + bytes.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            output.write(bytes);
            output.flush();
        }
        void pointServer() throws Exception {
            JSONObject metadata = lisaResourceMetadata();
            metadata.getJSONObject("postgis_layer").put("table","field_points").put("geometry_type","POINT");
            resourceMetadata = metadata.toString();
            points = serveFeatures = true;
        }
        final Thread thread;
        private static String headerLine(InputStream input) throws IOException {
            ByteArrayOutputStream line=new ByteArrayOutputStream();int next;
            while((next=input.read())!=-1) {
                if(next=='\n')return line.toString(StandardCharsets.US_ASCII.name()).replaceFirst("\r$","");
                if(line.size()>=8192)throw new IOException("Oversized fixture header");line.write(next);
            }
            return line.size()==0?null:line.toString(StandardCharsets.US_ASCII.name());
        }
        Endpoint() throws Exception {
            thread = new Thread(() -> {
                while (!server.isClosed()) try (Socket socket = server.accept()) {
                    socket.setSoTimeout(10000);
                    InputStream reader = socket.getInputStream();
                    String request = headerLine(reader), line; int length = 0;
                    while ((line = headerLine(reader)) != null && !line.isEmpty())
                        if (line.toLowerCase(Locale.ROOT).startsWith("content-length:")) length = Integer.parseInt(line.substring(line.indexOf(':') + 1).trim());
                    if(length<0||length>8*1024*1024)throw new IOException("Oversized fixture request");
                    if (points && cutFile && request.startsWith("POST /api/component/file_upload/upload")) {
                        assertTrue(length > 0);
                        assertTrue(reader.read() >= 0);
                        continue;
                    }
                    byte[] body = new byte[length]; int read = 0, count;
                    while (read < length && (count = reader.read(body, read, length - read)) > 0) read += count;
                    if(read!=length)throw new EOFException("Incomplete fixture request");
                    if (points && photoRequest(socket, request, body)) continue;
                    boolean mutation = !request.startsWith("GET ");
                    if (mutation) mutations.add(request + "\n" + new String(body, 0, read,StandardCharsets.UTF_8));
                    if (!mutation && holdRead) { readEntered.countDown(); assertTrue(releaseRead.await(30, TimeUnit.SECONDS)); }
                    int code = mutation ? status : 404;
                        if (rejectFirstPoint && request.startsWith("POST ")
                                && "/api/resource/1329/feature/".equals(URI.create(request.split(" ",3)[1]).getPath())
                                && "sample-0".equals(new JSONObject(new String(body,0,read,StandardCharsets.UTF_8))
                                        .getJSONObject("fields").getString("name"))) {
                            code = 403;
                            denials.incrementAndGet();
                        }
                    String response = "{}";
                    if(!mutation&&request.startsWith("GET /api/component/pyramid/pkg_version ")) {
                        versionReads.incrementAndGet();code=200;
                        response=new JSONObject().put("nextgisweb",txMode?"5.7.0":"4.0.0").toString();
                    } else if (!mutation && resourceMetadata != null && request.startsWith("GET /api/resource/1329 ")) {
                        resourceReads.incrementAndGet(); code = 200; response = resourceMetadata;
                    } else if(txMode&&URI.create(request.split(" ",3)[1]).getPath()
                            .startsWith("/api/resource/1329/feature/transaction/")) {
                        transactionRequests.add(request);
                        String[] parts=request.split(" ",3);String method=parts[0],path=URI.create(parts[1]).getPath();
                        String collection="/api/resource/1329/feature/transaction/";
                        if(method.equals("POST")&&path.equals(collection)) {
                            allocationBody = new String(body, 0, read, StandardCharsets.UTF_8);
                            int tid=500+transactionAllocations.incrementAndGet();code=200;
                            response=new JSONObject().put("id",tid).toString();
                        } else {
                            int tid=Integer.parseInt(path.substring(collection.length()));
                            if(method.equals("PUT")) {
                                transactionStages.incrementAndGet();JSONArray operations=new JSONArray(new String(body,0,read,StandardCharsets.UTF_8));
                                assertEquals(1,operations.length());JSONArray pair=operations.getJSONArray(0);
                                assertEquals(2,pair.length());assertEquals(0,pair.getInt(0));
                                stagedOperation=new JSONObject(pair.getJSONObject(1).toString());
                                assertEquals("feature.create",stagedOperation.getString("action"));
                                stagedTransactions.put(tid,stagedOperation);code=200;
                            } else if(method.equals("POST")) {
                                transactionCommits.incrementAndGet();JSONObject operation=stagedTransactions.get(tid);
                                assertNotNull("Only a staged operation can commit",operation);
                                // A repeated commit would really duplicate the external PostGIS write in this fixture.
                                featureWrites.incrementAndGet();int fid=remoteId.getAndIncrement();
                                byte[] wkb=android.util.Base64.decode(operation.getString("geom"),android.util.Base64.DEFAULT);
                                String wkt;
                                if (points) {
                                    java.nio.ByteBuffer input = java.nio.ByteBuffer.wrap(wkb).order(java.nio.ByteOrder.LITTLE_ENDIAN);
                                    assertEquals(1, input.get());
                                    assertEquals(1, input.getInt());
                                    wkt = "POINT (" + input.getDouble() + " " + input.getDouble() + ")";
                                    assertEquals(0, input.remaining());
                                } else {
                                    double[] xy=transactionLineCoordinates(wkb);
                                    wkt="LINESTRING ("+xy[0]+" "+xy[1]+", "+xy[2]+" "+xy[3]+")";
                                }
                                remoteFeatures.put(fid,new JSONObject().put("id",fid).put("geom",wkt)
                                        .put("fields",new JSONObject(operation.getJSONObject("fields").toString())).toString());
                                if(dropTransactionCommitResponse) {dropTransactionCommitResponse=false;continue;}
                                code=200;response="{\"status\":\"committed\"}";
                            } else if(method.equals("GET")) {
                                transactionResultReads.incrementAndGet();
                                if(unavailableTransactionResults.get()>0) {
                                    unavailableTransactionResults.decrementAndGet();code=503;response="{}";
                                } else if(transactionNotCommitted) {
                                    code=409;response="{\"exception\":\"TransactionNotCommitted\"}";
                                } else {
                                    code=200;response=new JSONArray().put(new JSONArray().put(0)
                                            .put(new JSONObject().put("action","feature.create").put("fid",42))).toString();
                                }
                            }
                        }
                    } else if(request.startsWith("PUT /api/resource/1329/feature/")&&code==200) {
                        java.util.regex.Matcher item=java.util.regex.Pattern.compile("/api/resource/1329/feature/(\\d+)")
                                .matcher(URI.create(request.split(" ",3)[1]).getPath());
                        if(item.matches()) {
                            int fid=Integer.parseInt(item.group(1));String existing=remoteFeatures.get(fid);
                            if(existing!=null) {
                                JSONObject updated=new JSONObject(existing),patch=new JSONObject(new String(body,0,read,StandardCharsets.UTF_8));
                                if(patch.has("fields")) {
                                    JSONObject values=updated.optJSONObject("fields");if(values==null)values=new JSONObject();
                                    JSONObject changed=patch.getJSONObject("fields");
                                    for(Iterator<String> names=changed.keys();names.hasNext();) {
                                        String name=names.next();values.put(name,changed.get(name));
                                    }
                                    updated.put("fields",values);
                                }
                                if(patch.has("geom"))updated.put("geom",patch.get("geom"));
                                remoteFeatures.put(fid,updated.toString());
                            }
                        }
                    } else if (request.startsWith("POST ") && code == 200) {
                        plainFeaturePosts.incrementAndGet();featureWrites.incrementAndGet();
                        int id = remoteId.getAndIncrement();
                        JSONObject saved = new JSONObject(new String(body,0,read,StandardCharsets.UTF_8)).put("id",id);
                        if (serverFilledName != null) saved.getJSONObject("fields").put("name",serverFilledName);
                        remoteFeatures.put(id,saved.toString());
                        if (dropCreationResponse) continue;
                        response = creationReply != null ? creationReply : "{\"id\":" + id + "}";
                    } else if (serveFeatures && request.startsWith("GET /api/resource/1329/feature_count")) {
                        code = 200;
                        JSONObject counts = new JSONObject().put("total_count",largeLayer ? 5001 : remoteFeatures.size());
                        if (largeLayer && request.contains("intersects=")) {
                            spatialRequests.incrementAndGet();
                            counts.put("filtered_count",remoteFeatures.size());
                        }
                        response = counts.toString();
                    } else if (!mutation && serveFeatures) {
                        java.util.regex.Matcher match = java.util.regex.Pattern.compile("/feature/(\\d+)").matcher(request);
                        boolean item=match.find();
                        if (item && remoteFeatures.containsKey(Integer.parseInt(match.group(1)))) {
                            code = 200; response = remoteFeatures.get(Integer.parseInt(match.group(1)));
                            if (points) {
                                int fid = Integer.parseInt(match.group(1));
                                JSONArray items = new JSONArray();
                                if (photoInfo.containsKey(fid)) items.put(photoInfo.get(fid));
                                response = new JSONObject(response).put("extensions",new JSONObject().put("attachment",items)).toString();
                            }
                        } else if(!item&&request.startsWith("GET /api/resource/1329/feature/")) {
                            JSONArray rows=new JSONArray();
                            for(String feature:remoteFeatures.values()) {
                                JSONObject row = new JSONObject(feature);
                                if (points && request.contains("extensions=attachment")) {
                                    JSONArray items = new JSONArray();
                                    JSONObject photo = photoInfo.get(row.getInt("id"));
                                    if (photo != null) items.put(photo);
                                    row.put("extensions",new JSONObject().put("attachment",items));
                                }
                                rows.put(row);
                            }
                            code=partial ? 206 : 200;response=rows.toString();
                        }
                    }
                    byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                    socket.getOutputStream().write(("HTTP/1.1 " + code + " Result\r\nContent-Type: application/json\r\nContent-Length: "
                            + bytes.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                    socket.getOutputStream().write(bytes); socket.getOutputStream().flush();
                } catch (SocketException stopped) { if (!server.isClosed()) error = stopped; }
                catch (Throwable failed) { error = failed; }
            }, "isolated-local-ngw"); thread.start();
        }
        List<Field> ordinaryFields() {
            return Collections.singletonList(new Field(GeoConstants.FTString, "name", "Name"));
        }
        String url() { return "http://127.0.0.1:" + server.getLocalPort(); }
        @Override public void close() throws Exception { server.close(); thread.join(10000); assertNull(error); }
    }
    static class Fixture implements AutoCloseable {
        final GISApplication app = (GISApplication) InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        final MapContentProviderHelper map = (MapContentProviderHelper) app.getMap();
        final Account account = new Account("local-delivery-" + UUID.randomUUID(), app.getAccountsType());
        final String layerBasename;
        NGWVectorLayerUI layer;
        final String path = map.getPath().getCanonicalPath();
        final File registry = new File(app.getExternalFilesDir(SettingsConstants.KEY_PREF_MAP), "collector_projects/collector_projects_registry.json");
        final byte[] registryBefore = registry.isFile() ? Files.readAllBytes(registry.toPath()) : null;
        final File deliveryOwner = new File(map.getPath(),ProjectRecoveryGuard.DELIVERY_OWNER);
        final byte[] deliveryOwnerBefore = deliveryOwner.isFile()?Files.readAllBytes(deliveryOwner.toPath()):null;
        final boolean lisaHistory;
        final boolean legacyHistory;
        final boolean points;
        final List<Field> ordinaryFields;
        Fixture(Endpoint endpoint) throws Exception {
            this(endpoint, false);
        }
        Fixture(Endpoint endpoint, boolean lisaHistory) throws Exception {
            this(endpoint, lisaHistory, false);
        }
        Fixture(Endpoint endpoint, boolean lisaHistory, boolean legacyHistory) throws Exception {
            points = endpoint.points;
            ordinaryFields = endpoint.ordinaryFields();
            this.lisaHistory = lisaHistory;
            this.legacyHistory = legacyHistory;
            this.layerBasename = legacyHistory || points
                    ? "local_delivery_line_" + UUID.randomUUID().toString().replace("-", "") : "local_delivery_line";
            assertTrue("Isolated emulator only", "ranchu".equals(android.os.Build.HARDWARE) || "goldfish".equals(android.os.Build.HARDWARE));
            cancelJobs();
            Bundle data = new Bundle(); data.putString("url", endpoint.url()); data.putString("login", "synthetic");
            assertTrue(AccountManager.get(app).addAccountExplicitly(account, "", data));
            ContentResolver.setIsSyncable(account, app.getAuthority(), 0);
            ContentResolver.setSyncAutomatically(account, app.getAuthority(), false);
            layer = create(map);
        }
        NGWVectorLayerUI create(MapContentProviderHelper owner) throws Exception {
            NGWVectorLayerUI vector = new NGWVectorLayerUI(app, new File(owner.getPath(), layerBasename));
            owner.addLayer(vector); vector.setName("Saved line"); vector.beginBulkImport();
            vector.create(points ? GeoConstants.GTPoint : GeoConstants.GTLineString, lisaHistory ? lisaHistoryFields(legacyHistory)
                    : ordinaryFields);
            vector.endBulkImport(); vector.setAccountName(account.name); vector.setRemoteId(1329);
            JSONObject config = vector.toJSON(); config.put("ngw_layer_type", Connection.NGWResourceTypePostgisLayer); vector.fromJSON(config);
            assertTrue(vector.save()); assertTrue(owner.save()); return vector;
        }
        long savedLine(NGWVectorLayer vector, boolean automatic) throws Exception {
            vector.setSyncType(Constants.SYNC_ALL);
            vector.setSyncDirection(automatic ? 3 : 2);
            ContentValues row = new ContentValues(); row.put("name", "field-line");
            row.put(Constants.FIELD_GEOM, GeoGeometryFactory.fromWKT("LINESTRING (1 2, 3 4)", GeoConstants.CRS_WEB_MERCATOR).toBlob());
            long id = vector.insertAddChanges(row); assertTrue(id >= 10000000);
            vector.setSyncDirection(3); assertTrue(vector.save()); return id;
        }
        long raw226Line(String name) throws Exception {
            assertTrue(lisaHistory && legacyHistory);
            layer.setSyncType(Constants.SYNC_ALL);layer.setSyncDirection(2);
            JSONObject config=layer.toJSON();config.put("ngw_version_major",4);layer.fromJSON(config);
            SQLiteDatabase db=DatabaseContext.getDatabaseForLayer(layer,false);
            String changes=layer.getChangeTableName();
            assertEquals(0,FeatureChanges.getChangeCount(db,changes));
            db.execSQL("DROP TABLE \""+changes+"\"");
            db.execSQL("CREATE TABLE \""+changes+"\"(_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    +"feature_id INTEGER,operation INTEGER,attach_id INTEGER,attach_operation INTEGER)");
            ContentValues row=new ContentValues();row.put(Constants.FIELD_ID,10000001);
            row.put("name",name);row.put("created_at",1700000000000L);row.put("created_by","old-client");
            row.put("business_integer",0);row.putNull("business_long_null");row.putNull("business_real_null");
            row.put(Constants.FIELD_GEOM,GeoGeometryFactory.fromWKT("LINESTRING (1 2, 3 4)",
                    GeoConstants.CRS_WEB_MERCATOR).toBlob());
            assertEquals(10000001,db.insertOrThrow(layer.getPath().getName(),null,row));
            raw226Change(10000001,Constants.CHANGE_OPERATION_NEW,-1,0);
            assertFalse("The historic queue must really lack the UUID column",FeatureChanges.hasOperationIdentity(db,changes));
            assertTrue(UploadOperationJournal.entries(db,layer.getPath().getName()).isEmpty());
            assertTrue(layer.save());assertTrue(map.save());
            return 10000001;
        }
        long raw226Change(long feature,int operation,long attachment,int attachmentOperation) {
            ContentValues change=new ContentValues();change.put(Constants.FIELD_FEATURE_ID,feature);
            change.put(Constants.FIELD_OPERATION,operation);change.put(Constants.FIELD_ATTACH_ID,attachment);
            change.put(Constants.FIELD_ATTACH_OPERATION,attachmentOperation);
            return DatabaseContext.getDatabaseForLayer(layer,false).insertOrThrow(layer.getChangeTableName(),null,change);
        }
        void reopenLayerFromSaved226Config() throws Exception {
            reopenSavedLayer();
            assertFalse(FeatureChanges.hasOperationIdentity(DatabaseContext.getDatabaseForLayer(layer,false),layer.getChangeTableName()));
            assertEquals(1,pending(layer));layer.setSyncDirection(3);assertTrue(layer.save());assertTrue(map.save());
        }
        void reopenSavedLayer() throws Exception {
            File directory=layer.getPath();int index=map.removeLayer(layer);layer.setParent(null);
            NGWVectorLayerUI reopened=new NGWVectorLayerUI(app,directory);
            assertTrue("The saved old layer must reopen",reopened.load());
            map.insertLayer(index,reopened);layer=reopened;
        }
        void setCachedServerVersion() throws Exception {
            setCachedServerVersion(5);
        }
        void setCachedServerVersion(int cachedServerMajor) throws Exception {
            JSONObject config=layer.toJSON();config.put("ngw_version_major",cachedServerMajor);
            config.put(GeoConstants.GEOJSON_CRS,GeoConstants.CRS_WEB_MERCATOR);layer.fromJSON(config);
            layer.setSyncDirection(3);assertTrue(layer.save());assertTrue(map.save());
        }
        UploadOperationJournal.Entry creationReceipt() {
            for(UploadOperationJournal.Entry entry:UploadOperationJournal.entries(
                    DatabaseContext.getDatabaseForLayer(layer,false),layer.getPath().getName()))
                if("create".equals(entry.operation))return entry;
            throw new AssertionError("The legacy creation receipt is missing");
        }

        void cancelJobs() throws Exception { WorkManager.getInstance(app).cancelAllWorkByTag("local-changes-upload").getResult().get(10, TimeUnit.SECONDS); }
        long pending(NGWVectorLayer vector) { return FeatureChanges.getChangeCount(DatabaseContext.getDatabaseForLayer(vector, true), vector.getChangeTableName()); }
        boolean send() { return LocalChangesWorker.uploadProject(app, path); }
        void awaitSent(NGWVectorLayer vector) throws Exception {
            long deadline = android.os.SystemClock.elapsedRealtime() + 60000;
            while (pending(vector) > 0 && android.os.SystemClock.elapsedRealtime() < deadline) Thread.sleep(100);
            assertEquals("The committed edit must trigger automatic delivery", 0, pending(vector));
        }
        @Override public void close() throws Exception {
            Thread.sleep(1200); cancelJobs();
            assertTrue(layer.delete(false)); map.save();
            assertTrue(AccountManager.get(app).removeAccountExplicitly(account));
            if(deliveryOwnerBefore!=null)Files.write(deliveryOwner.toPath(),deliveryOwnerBefore);
            else if(deliveryOwner.exists())assertTrue(deliveryOwner.delete());
        }
    }
    private static final String[] LISA_HISTORY_FIELDS = {"created_at", "updated_at", "deleted_at",
            "created_by", "updated_by", "deleted_by", "deletion_operation_id"};
    private static List<Field> lisaHistoryFields() {
        return lisaHistoryFields(false);
    }
    private static List<Field> lisaHistoryFields(boolean legacy) {
        List<Field> fields = new ArrayList<>();
        fields.add(new Field(GeoConstants.FTString, "name", "Name"));
        for (String name : legacy ? new String[]{"created_at", "updated_at"}
                : new String[]{"created_at", "updated_at", "deleted_at"})
            fields.add(new Field(GeoConstants.FTDateTime, name, name));
        for (String name : legacy ? new String[]{"created_by", "updated_by"}
                : new String[]{"created_by", "updated_by", "deleted_by"})
            fields.add(new Field(GeoConstants.FTString, name, name));
        if (!legacy) fields.add(new Field(GeoConstants.FTLong, "deletion_operation_id", "deletion_operation_id"));
        fields.add(new Field(GeoConstants.FTInteger, "business_integer", "business_integer"));
        fields.add(new Field(GeoConstants.FTLong, "business_long_null", "business_long_null"));
        fields.add(new Field(GeoConstants.FTReal, "business_real_null", "business_real_null"));
        return fields;
    }
    private static JSONObject lisaResourceMetadata() throws Exception {
        return lisaResourceMetadata(false);
    }
    static JSONObject lisaResourceMetadata(boolean legacy) throws Exception {
        JSONArray fields = new JSONArray();
        for (Field field : lisaHistoryFields(legacy)) {
            String datatype;
            switch (field.getType()) {
                case GeoConstants.FTDateTime: datatype = "DATETIME"; break;
                case GeoConstants.FTLong: datatype = "BIGINT"; break;
                case GeoConstants.FTInteger: datatype = "INTEGER"; break;
                case GeoConstants.FTReal: datatype = "REAL"; break;
                default: datatype = "STRING";
            }
            fields.put(new JSONObject().put("keyname", field.getName()).put("datatype", datatype)
                    .put("display_name", field.getAlias()).put("required", false));
        }
        return new JSONObject().put("resource", new JSONObject().put("id", 1329).put("cls", "postgis_layer"))
                .put("postgis_layer", new JSONObject().put("schema", "dynamic").put("table", "field_lines")
                        .put("geometry_type", "LINESTRING").put("srs", new JSONObject().put("id", 3857)))
                .put("feature_layer", new JSONObject().put("fields", fields));
    }
    private static void assertLocalHistoryAndNumbers(Fixture f, long featureId) {
        SQLiteDatabase db = DatabaseContext.getDatabaseForLayer(f.layer, false);
        try (Cursor row = db.query(f.layer.getPath().getName(), null, Constants.FIELD_ID + "=?",
                new String[]{Long.toString(featureId)}, null, null, null)) {
            assertTrue("The saved feature must remain in the layer", row.moveToFirst());
            assertEquals(1700000000000L, row.getLong(row.getColumnIndexOrThrow("created_at")));
            assertEquals("server-created", row.getString(row.getColumnIndexOrThrow("created_by")));
            for (String name : new String[]{"updated_at", "deleted_at", "updated_by", "deleted_by",
                    "deletion_operation_id", "business_long_null", "business_real_null"})
                assertTrue(name + " must remain SQL NULL", row.isNull(row.getColumnIndexOrThrow(name)));
            assertEquals(0, row.getInt(row.getColumnIndexOrThrow("business_integer")));
        }
    }
    private static String queuedOperationId(Fixture f) {
        assertEquals("Only the current saved edit must be pending", 1L, f.pending(f.layer));
        SQLiteDatabase db = DatabaseContext.getDatabaseForLayer(f.layer, false);
        String changes = f.layer.getChangeTableName();
        long changeId = FeatureChanges.getLastChangeRecordId(db, changes);
        assertTrue("The saved edit must have a queue record", changeId != Constants.NOT_FOUND);
        String operationId = FeatureChanges.operationId(db, changes, changeId);
        assertNotNull("The saved edit must already have an immutable identity", operationId);
        assertFalse(operationId.isEmpty());
        return operationId;
    }
    private static void assertHistoryFreeDurablePayload(Fixture f, String request, String operationId,
                                                       String operation, String expectedName) throws Exception {
        String payload = request.substring(request.indexOf('\n') + 1);
        JSONObject body = new JSONObject(payload), fields = body.getJSONObject("fields");
        assertEquals(expectedName, fields.getString("name"));
        for (String name : LISA_HISTORY_FIELDS)
            assertFalse(name + " is owned by the server", fields.has(name));
        assertEquals(4, fields.length());
        assertTrue(fields.has("business_integer")); assertEquals(0, fields.getInt("business_integer"));
        assertTrue(fields.has("business_long_null")); assertFalse(fields.isNull("business_long_null"));
        assertEquals(0L, fields.getLong("business_long_null"));
        assertTrue(fields.has("business_real_null")); assertFalse(fields.isNull("business_real_null"));
        assertEquals(0d, fields.getDouble("business_real_null"), 0d);
        assertTrue(body.getString("geom").contains("LINESTRING"));
        UploadOperationJournal.Entry receipt = UploadOperationJournal.find(
                DatabaseContext.getDatabaseForLayer(f.layer, false), f.layer.getPath().getName(), operationId);
        assertNotNull("The current saved edit must have its own durable receipt", receipt);
        assertEquals(operationId, receipt.id); assertEquals(operation, receipt.operation);
        assertEquals(UploadOperationJournal.CONFIRMED, receipt.state);
        assertEquals("The durable snapshot must be the exact HTTP body", receipt.payload, payload);
    }
    private static boolean flushBeforeReplacement(Fixture f) throws Exception {
        java.lang.reflect.Method flush = GISApplication.class.getDeclaredMethod(
                "flushLayerEditsBeforeReplacement", NGWVectorLayer.class);
        flush.setAccessible(true);
        return (Boolean) flush.invoke(f.app, f.layer);
    }
    private static void assertLegacyRow(Fixture f, long id, byte[] geometry, String name) {
        try (Cursor row = DatabaseContext.getDatabaseForLayer(f.layer, false).query(
                f.layer.getPath().getName(), null, Constants.FIELD_ID + "=?",
                new String[]{Long.toString(id)}, null, null, null)) {
            assertTrue(row.moveToFirst());
            assertEquals(name, row.getString(row.getColumnIndexOrThrow("name")));
            assertArrayEquals(geometry, row.getBlob(row.getColumnIndexOrThrow(Constants.FIELD_GEOM)));
            assertEquals(1700000000000L, row.getLong(row.getColumnIndexOrThrow("created_at")));
            assertEquals("old-client", row.getString(row.getColumnIndexOrThrow("created_by")));
            for (String field : new String[]{"updated_at", "updated_by", "business_long_null", "business_real_null"})
                assertTrue(field, row.isNull(row.getColumnIndexOrThrow(field)));
            for (String field : new String[]{"deleted_at", "deleted_by", "deletion_operation_id"})
                assertEquals("The old physical schema must survive until edits are delivered", -1, row.getColumnIndex(field));
        }
    }
    static String accepted226Line(long serverId,String name) throws Exception {
        return new JSONObject().put("id",serverId).put("geom","LINESTRING (1 2, 3 4)")
                .put("fields",new JSONObject().put("name",name).put("business_integer",0)
                        .put("business_long_null",0).put("business_real_null",0)).toString();
    }
    static byte[] testJpeg(int index) throws Exception {
        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(96, 80, android.graphics.Bitmap.Config.ARGB_8888);
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            bitmap.eraseColor(android.graphics.Color.rgb(22 * index, 130, 150));
            assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 94, bytes));
            return bytes.toByteArray();
        } finally { bitmap.recycle(); }
    }

    static void seedPoints(Fixture f, int count, boolean legacy) throws Exception {
        f.layer.setSyncType(Constants.SYNC_ALL);
        f.layer.setSyncDirection(3);
        SQLiteDatabase db = DatabaseContext.getDatabaseForLayer(f.layer, false);
        String changes = f.layer.getChangeTableName();
        assertEquals(0, f.pending(f.layer));
        if (legacy) {
            db.execSQL("DROP TABLE \"" + changes + "\"");
            db.execSQL("CREATE TABLE \"" + changes + "\"(_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "feature_id INTEGER,operation INTEGER,attach_id INTEGER,attach_operation INTEGER)");
        }
        for (int i = 0; i < count; i++) {
            long fid = 10000001 + i, aid = 10000050 + i;
            ContentValues row = new ContentValues();
            row.put("_id",fid);
            row.put("name","sample-" + i);
            row.put("business_integer",i);
            row.put("created_by","old-client");
            row.put(Constants.FIELD_GEOM,new GeoPoint(10 + i,20 + i).toBlob());
            db.insertOrThrow(f.layer.getPath().getName(),null,row);
            File folder = new File(f.layer.getPath(), Long.toString(fid));
            assertTrue(folder.mkdirs());
            byte[] jpeg = testJpeg(i);
            Files.write(new File(folder, Long.toString(aid)).toPath(),jpeg);
            AttachItem photo = new AttachItem(Long.toString(aid),"sample-" + i + ".jpg","image/jpeg","field",jpeg.length);
            Files.write(new File(folder,"meta.json").toPath(),
                    new JSONArray().put(photo.toJSON()).toString().getBytes(StandardCharsets.UTF_8));
            if (legacy) {
                f.raw226Change(fid,Constants.CHANGE_OPERATION_NEW,-1,0);
                f.raw226Change(fid,Constants.CHANGE_OPERATION_ATTACH,aid,Constants.CHANGE_OPERATION_NEW);
            } else {
                FeatureChanges.add(db,changes,fid,Constants.CHANGE_OPERATION_NEW);
                FeatureChanges.add(db,changes,fid,aid,Constants.CHANGE_OPERATION_NEW);
            }
        }
        assertTrue(f.layer.save()); assertTrue(f.map.save());
        assertEquals(count*2, f.pending(f.layer));
    }


    private static void assertPairs(Endpoint endpoint, Fixture f, int count) throws Exception {
        assertEquals(0, f.pending(f.layer));
        assertEquals(count, endpoint.remoteFeatures.size());
        assertEquals(count, endpoint.featureWrites.get());
        assertEquals(count, endpoint.associations);
        assertEquals(count, endpoint.photos.size());
        SQLiteDatabase db = DatabaseContext.getDatabaseForLayer(f.layer,false);
        assertEquals(count * 2, UploadOperationJournal.count(db,f.layer.getPath().getName(),UploadOperationJournal.CONFIRMED));
        Set<Integer> seen = new HashSet<>();
        for (Map.Entry<Integer,String> pair : endpoint.remoteFeatures.entrySet()) {
            int fid = pair.getKey();
            JSONObject remote = new JSONObject(pair.getValue());
            JSONObject fields = remote.getJSONObject("fields");
            int index = fields.getInt("business_integer");
            assertTrue(index >= 0 && index < count && seen.add(index));
            assertFalse(fields.has("created_by"));
            assertEquals("sample-" + index, fields.getString("name"));
            assertEquals("POINT (" + (10+index) + ".0 " + (20+index) + ".0)",remote.getString("geom"));
            assertEquals("sample-" + index + ".jpg", endpoint.photoInfo.get(fid).getString("name"));
            assertArrayEquals(testJpeg(index),endpoint.photos.get(fid));
            assertArrayEquals(testJpeg(index),Files.readAllBytes(new File(f.layer.getPath(),fid + "/" + (fid+100)).toPath()));
        }
        assertTrue(f.send());
        assertEquals(count, endpoint.featureWrites.get());
        assertEquals(count, endpoint.associations);
    }

    @Test public void threeOfFivePhotosThenReopenAndSendOnlyTheRemainder() throws Exception {
        try (Endpoint endpoint = new Endpoint()) {
            endpoint.pointServer();
            try (Fixture f = new Fixture(endpoint,true,true)) {
                seedPoints(f,5,false);
                String uid = CollectorProjectRegistry.getActiveProject(f.app).getProjectUid();
                long full = ProjectSyncState.lastComplete(f.app,f.path);
                endpoint.stopAfterAssociations = 3;
                assertFalse(f.send());
                assertEquals(5, endpoint.featureWrites.get());
                assertEquals(3, endpoint.associations);
                assertEquals(2, f.pending(f.layer));
                f.reopenSavedLayer();
                var page = com.nextgis.maplibui.util.LocalChangesRepository.load(f.app,uid,1,0);
                assertEquals(2, page.pendingFiles);
                assertEquals(0, page.pendingFeatures);
                assertEquals(ProjectSyncState.Outcome.PARTIAL, page.attempt.outcome);
                assertEquals(5, page.attempt.plannedObjects);
                assertEquals(5, page.attempt.created);
                assertEquals(5, page.attempt.plannedFiles);
                assertEquals(3, page.attempt.attachments);
                assertEquals(full, page.lastFullSync);
                endpoint.stopAfterAssociations = Integer.MAX_VALUE;
                assertTrue(f.send());
                var finished = ProjectSyncState.lastAttempt(f.app,f.path,uid);
                assertEquals(2, finished.plannedFiles);
                assertEquals(2, finished.attachments);
                assertEquals(0, finished.created);
                assertEquals(ProjectSyncState.Outcome.UPLOADED, finished.outcome);
                assertEquals(full, ProjectSyncState.lastComplete(f.app,f.path));
                assertPairs(endpoint,f,5);
            }
        }
    }

    @Test public void fieldPointsNine503ReopenOldQueueAndConfirmAllEighteen() throws Exception {
        try (Endpoint endpoint = new Endpoint()) {
            endpoint.pointServer();
            try (Fixture f = new Fixture(endpoint,true,true)) {
                seedPoints(f,9,false);
                // The old request included audit fields. Retain its bytes even after the
                // resource starts returning authoritative schema metadata again.
                endpoint.resourceMetadata = null;
                endpoint.status = 503;
                assertFalse(f.send());
                assertEquals(18,f.pending(f.layer));
                assertEquals(9,endpoint.mutations.size());
                assertEquals(0,endpoint.featureWrites.get());
                String frozen = f.creationReceipt().payload;
                String identity = f.creationReceipt().id;
                assertTrue(new JSONObject(frozen).getJSONObject("fields").has("created_by"));
                assertEquals(9,UploadOperationJournal.count(DatabaseContext.getDatabaseForLayer(f.layer,false),
                        f.layer.getPath().getName(),UploadOperationJournal.UNCERTAIN));
                f.reopenSavedLayer();
                endpoint.pointServer();
                endpoint.status = 200;
                assertEquals(frozen,UploadOperationJournal.find(DatabaseContext.getDatabaseForLayer(f.layer,false),
                        f.layerBasename,identity).payload);
                assertTrue(f.send());
                assertPairs(endpoint,f,9);
                assertEquals(UploadOperationJournal.CONFIRMED, UploadOperationJournal.find(
                        DatabaseContext.getDatabaseForLayer(f.layer,false), f.layerBasename,identity).state);
            }
        }
    }

    @Test public void fieldPointsNineAcceptedBeforeDisconnectAreRecoveredFromLegacyQueue() throws Exception {
        try (Endpoint endpoint = new Endpoint()) {
            endpoint.pointServer();
            try (Fixture f = new Fixture(endpoint,true,true)) {
                seedPoints(f,9,true);
                f.reopenSavedLayer();

                endpoint.dropCreationResponse = true;
                assertFalse(f.send());
                assertEquals(9,endpoint.featureWrites.get());
                assertEquals(0,endpoint.associations);
                assertEquals(18,f.pending(f.layer));
                endpoint.dropCreationResponse = false;
                f.reopenSavedLayer();

                assertTrue(f.send());
                assertPairs(endpoint,f,9);
                assertEquals(9,endpoint.plainFeaturePosts.get());
            }
        }
    }

    @Test public void deniedPointDoesNotBlockAnotherPhotoOrOfficePullOnTheSamePass() throws Exception {
        try (Endpoint endpoint = new Endpoint()) {
            endpoint.pointServer();
            endpoint.rejectFirstPoint = true;
            try (Fixture f = new Fixture(endpoint,true,false)) {
                seedPoints(f,2,false);
                SQLiteDatabase db = DatabaseContext.getDatabaseForLayer(f.layer,false);
                long last=ProjectSyncState.lastComplete(f.app,f.path);
                ContentValues previous=new ContentValues();
                previous.put("_id",80);previous.put("name","previous");
                previous.put(Constants.FIELD_GEOM,new GeoPoint(51,61).toBlob());
                db.insertOrThrow(f.layerBasename,null,previous);
                endpoint.remoteFeatures.put(80,new JSONObject().put("id",80).put("geom","POINT (51 61)")
                        .put("fields",new JSONObject().put("name","office").put("business_integer",8)).toString());
                SyncResult partial=new SyncResult();
                try (SyncWorkspaceSession session=new SyncWorkspaceSession(f.map);
                     SyncWorkspaceSession.Scope ignored=session.enter()) {
                    f.layer.sync(f.app.getAuthority(),android.util.Pair.create(4,0),partial);
                    long end=android.os.SystemClock.elapsedRealtime()+60000;
                    while(!session.isQuiet() && android.os.SystemClock.elapsedRealtime()<end) {
                        session.expireUndelivered();
                        session.waitForProgress();
                    }
                    assertTrue("Unfinished callbacks after mixed pass",session.isQuiet());
                }
                assertEquals("Refused the first feature",1,endpoint.denials.get());
                assertTrue("A refused operation cannot yield full success",partial.hasError());
                assertEquals(1,endpoint.featureWrites.get());
                assertEquals(2,f.pending(f.layer));
                assertEquals("sample-1",new JSONObject(endpoint.remoteFeatures.get(42))
                        .getJSONObject("fields").getString("name"));
                assertEquals(1,endpoint.associations);
                assertArrayEquals(testJpeg(1),endpoint.photos.get(42));
                try(Cursor c=db.query(f.layerBasename,new String[]{"_id","name"},"_id IN (80,10000001)",
                        null,null,null,"_id")) {
                    assertEquals(2,c.getCount());
                    assertTrue(c.moveToFirst());assertEquals("office",c.getString(1));
                    assertTrue(c.moveToNext());assertEquals("sample-0",c.getString(1));
                }
                assertArrayEquals(testJpeg(0),Files.readAllBytes(new File(f.layer.getPath(),"10000001/10000050").toPath()));
                assertEquals(last,ProjectSyncState.lastComplete(f.app,f.path));
                endpoint.rejectFirstPoint=false;
                f.reopenSavedLayer();
                assertTrue(f.send());assertTrue(f.send());
                assertEquals(0,f.pending(f.layer));
                assertEquals(2,endpoint.featureWrites.get());assertEquals(2,endpoint.associations);
                assertEquals(3,endpoint.remoteFeatures.size());
                assertArrayEquals(testJpeg(0),endpoint.photos.get(43));
                assertArrayEquals(testJpeg(1),endpoint.photos.get(42));
                assertEquals(last,ProjectSyncState.lastComplete(f.app,f.path));
            }
        }
    }

    @Test public void fieldPointsLostResponsePartialThenConflictDoesNotBlockOthers() throws Exception {
        try (Endpoint endpoint = new Endpoint()) {
            endpoint.pointServer();
            try (Fixture f = new Fixture(endpoint,true,true)) {
                seedPoints(f,9,false);
                endpoint.dropCreationResponse = true;
                assertFalse(f.send());
                assertEquals(9,endpoint.featureWrites.get());
                assertEquals(18,f.pending(f.layer));
                endpoint.dropCreationResponse = false;
                f.reopenSavedLayer();
                endpoint.partial = true;
                assertFalse(f.send());
                assertEquals(18,f.pending(f.layer));
                assertEquals(9,endpoint.featureWrites.get());
                endpoint.partial = false;
                // A distinct local record already occupies the target. Never replace it.
                SQLiteDatabase db = DatabaseContext.getDatabaseForLayer(f.layer,false);
                ContentValues existing = new ContentValues();
                existing.put("_id",42);
                existing.put("name","unrelated");
                existing.put(Constants.FIELD_GEOM,new GeoPoint(80,90).toBlob());
                db.insertOrThrow(f.layerBasename,null,existing);
                assertTrue(f.send());
                f.reopenSavedLayer();
                assertTrue(f.send());
                assertTrue(f.send());
                assertArrayEquals(testJpeg(0),endpoint.photos.get(42));
                try (Cursor local = db.query(f.layerBasename,new String[]{"name"},"_id=42",null,null,null,null)) {
                    assertTrue(local.moveToFirst());
                    assertEquals("unrelated",local.getString(0));
                }
                assertEquals(9,endpoint.remoteFeatures.size());
                assertEquals(9,endpoint.featureWrites.get());
                assertEquals(9,endpoint.associations);
                assertEquals(0, f.pending(f.layer));
            }
        }
    }

    // Resolve an indistinguishable pair without changing either server history.
    // Neither server record may be changed, merged or discarded on the full pull.
    @Test public void conflictingPointKeepsOfficeAndRecoversTheSeparateCopyAfterLostReply() throws Exception {
        try (Endpoint endpoint = new Endpoint()) {
            endpoint.pointServer();
            try (Fixture f = new Fixture(endpoint,true,false)) {
                seedPoints(f,1,false);
                endpoint.dropCreationResponse = true;
                assertFalse(f.send());
                JSONObject office = new JSONObject(endpoint.remoteFeatures.get(42));
                office.getJSONObject("fields").put("name","office").put("updated_by","trigger");
                endpoint.remoteFeatures.put(42,office.toString());
                f.reopenSavedLayer();
                assertFalse(f.send());
                assertEquals(2,endpoint.remoteFeatures.size());
                assertEquals("sample-0",new JSONObject(endpoint.remoteFeatures.get(43))
                        .getJSONObject("fields").getString("name"));
                endpoint.dropCreationResponse = false;
                f.reopenSavedLayer();
                assertTrue(f.send());
                assertTrue(f.send());
                assertTrue(f.send());
                assertEquals(office.toString(),endpoint.remoteFeatures.get(42));
                assertFalse(endpoint.photos.containsKey(42));
                assertEquals(2,endpoint.featureWrites.get());
                assertEquals(2,endpoint.remoteFeatures.size());
                assertArrayEquals(testJpeg(0),endpoint.photos.get(43));
                assertEquals(1,endpoint.associations);
                assertEquals(0,f.pending(f.layer));
            }
        }
    }

    @Test public void largeLayerUsesCompleteSpatialMatchAndDoesNotTreatEmptySubsetAsAbsence() throws Exception {
        try (Endpoint endpoint = new Endpoint()) {
            endpoint.pointServer();
            try (Fixture f = new Fixture(endpoint,true,false)) {
                seedPoints(f,1,false);
                endpoint.dropCreationResponse = true;
                assertFalse(f.send());
                endpoint.largeLayer = true;
                endpoint.dropCreationResponse = false;
                String point = endpoint.remoteFeatures.remove(42);
                assertFalse(f.send());
                assertEquals(1,endpoint.featureWrites.get());
                endpoint.remoteFeatures.put(42,point);
                f.reopenSavedLayer();
                assertTrue(f.send());
                assertTrue(f.send());
                assertTrue(endpoint.spatialRequests.get() >= 2);
                assertPairs(endpoint,f,1);
            }
        }
    }

    @Test public void fieldPointsSameValuesDifferentServerIdsBothHistoriesSurvive() throws Exception {
        try (Endpoint endpoint = new Endpoint()) {
            endpoint.pointServer();
            try (Fixture f = new Fixture(endpoint,true,false)) {
                seedPoints(f,1,false);
                endpoint.dropCreationResponse = true;
                assertFalse(f.send());
                endpoint.dropCreationResponse = false;
                JSONObject first = new JSONObject(endpoint.remoteFeatures.get(42));
                JSONObject second = new JSONObject(first.toString()).put("id",99);
                first.getJSONObject("fields").put("created_by","history-A");
                second.getJSONObject("fields").put("created_by","history-B");
                endpoint.remoteFeatures.put(42, first.toString());
                endpoint.remoteFeatures.put(99, second.toString());
                endpoint.losePhotoAck = true;
                assertFalse(f.send());
                assertEquals(2,endpoint.remoteFeatures.size());
                assertEquals(1,f.pending(f.layer));
                assertEquals(1,endpoint.associations);
                f.reopenSavedLayer();
                endpoint.losePhotoAck = false;
                assertTrue(f.send());
                assertTrue(f.send());
                assertEquals(0,f.pending(f.layer));
                assertEquals(1,endpoint.featureWrites.get());
                assertEquals(1,endpoint.associations);
                assertFalse(endpoint.photos.containsKey(99));
                assertArrayEquals(testJpeg(0),endpoint.photos.get(42));
                assertEquals(first.toString(),endpoint.remoteFeatures.get(42));
                assertEquals(second.toString(),endpoint.remoteFeatures.get(99));
                try (SyncWorkspaceSession session = new SyncWorkspaceSession(f.map);
                     SyncWorkspaceSession.Scope scope = session.enter()) {
                    assertTrue(f.layer.getChangesFromServer(f.app.getAuthority(),new SyncResult()));
                }
                SQLiteDatabase db=DatabaseContext.getDatabaseForLayer(f.layer,false);
                try (Cursor cursor=db.query(f.layerBasename,new String[]{"_id","created_by"},
                        null,null,null,null,"_id")) {
                    assertEquals(2,cursor.getCount());
                    assertTrue(cursor.moveToNext()); assertEquals(42,cursor.getLong(0)); assertEquals("history-A",cursor.getString(1));
                    assertTrue(cursor.moveToNext()); assertEquals(99,cursor.getLong(0)); assertEquals("history-B",cursor.getString(1));
                }
                assertEquals(0,f.pending(f.layer));
            }
        }
    }

    @Test public void missingRemoteGeometryPreservesRowsPendingPhotoAndLaterRecovery() throws Exception {
        try (Endpoint endpoint = new Endpoint()) {
            endpoint.pointServer();
            try (Fixture f = new Fixture(endpoint, true, false);
                 SyncWorkspaceSession session = new SyncWorkspaceSession(f.map);
                 SyncWorkspaceSession.Scope scope = session.enter()) {
                seedPoints(f, 1, false);
                byte[] original = new GeoPoint(31, 41).toBlob();
                SQLiteDatabase db = DatabaseContext.getDatabaseForLayer(f.layer, false);
                ContentValues saved = new ContentValues();
                saved.put("_id", 42);
                saved.put("name", "saved");
                saved.put(Constants.FIELD_GEOM, original);
                db.insertOrThrow(f.layerBasename, null, saved);
                JSONObject row = new JSONObject().put("id", 42).put("geom", JSONObject.NULL)
                        .put("fields", new JSONObject().put("name", "remote"));
                endpoint.remoteFeatures.put(42, row.toString());
                endpoint.remoteFeatures.put(43, row.put("id", 43).toString());
                endpoint.remoteFeatures.put(44, row.put("id", 44).put("geom", "POINT (12 34)").toString());
                assertFalse(f.layer.getChangesFromServer(f.app.getAuthority(), new SyncResult()));
                try (Cursor cursor = db.query(f.layerBasename, null, "_id < 10000000", null, null, null, "_id")) {
                    assertEquals(2, cursor.getCount());
                    assertTrue(cursor.moveToFirst());
                    assertEquals(42, cursor.getLong(cursor.getColumnIndexOrThrow("_id")));
                    assertEquals("saved", cursor.getString(cursor.getColumnIndexOrThrow("name")));
                    assertArrayEquals(original, cursor.getBlob(cursor.getColumnIndexOrThrow(Constants.FIELD_GEOM)));
                    assertTrue(cursor.moveToNext());
                    assertEquals(44, cursor.getLong(cursor.getColumnIndexOrThrow("_id")));
                }
                endpoint.remoteFeatures.put(43, row.put("id", 43).put("geom", "POINT (15 16)").toString());
                assertFalse(f.layer.getChangesFromServer(f.app.getAuthority(), new SyncResult()));
                try (Cursor cursor = db.query(f.layerBasename, null, "_id = 43", null, null, null, null)) {
                    assertTrue(cursor.moveToFirst());
                    assertEquals("remote", cursor.getString(cursor.getColumnIndexOrThrow("name")));
                }
                assertEquals(2, f.pending(f.layer));
                assertArrayEquals(testJpeg(0), Files.readAllBytes(new File(f.layer.getPath(), "10000001/10000050").toPath()));
                assertEquals(0, endpoint.featureWrites.get());
            }
        }
    }

    @Test public void fieldPointsLegacyPreUuidQueueAndInterruptedPhotoThenLostAssociation() throws Exception {
        try (Endpoint endpoint = new Endpoint()) {
            endpoint.pointServer();
            try (Fixture f = new Fixture(endpoint,true,true)) {
                seedPoints(f,1,true);
                f.reopenSavedLayer();

                endpoint.cutFile = true;
                assertFalse(f.send());
                assertEquals(1,endpoint.featureWrites.get());
                assertEquals(0,endpoint.associations);
                assertEquals(1,f.pending(f.layer));
                assertArrayEquals(testJpeg(0), Files.readAllBytes(new File(f.layer.getPath(),"42/10000050").toPath()));
                endpoint.cutFile = false;
                endpoint.losePhotoAck = true;
                assertFalse(f.send());
                assertEquals(1,endpoint.associations);
                assertEquals(1,f.pending(f.layer));
                f.reopenSavedLayer();
                endpoint.losePhotoAck = false;
                endpoint.missingPhotoList = true;
                assertFalse(f.send());
                endpoint.missingPhotoList = false;

                assertTrue(f.send());
                assertPairs(endpoint,f,1);
            }
        }
    }

    @Test public void real226QueueReopensUnknownAndWaitsForCompleteSearchBeforeReplacement() throws Exception {
        try(Endpoint endpoint=new Endpoint();Fixture f=new Fixture(endpoint,true,true)) {
            endpoint.resourceMetadata=lisaResourceMetadata().toString();
            long local=f.raw226Line("raw-226-line");f.reopenLayerFromSaved226Config();
            byte[] geometry=GeoGeometryFactory.fromWKT("LINESTRING (1 2, 3 4)",GeoConstants.CRS_WEB_MERCATOR).toBlob();
            assertFalse("Unknown old POST outcome cannot permit a layer replacement",flushBeforeReplacement(f));
            assertTrue(endpoint.mutations.isEmpty());assertEquals(1,f.pending(f.layer));
            UploadOperationJournal.Entry unknown=f.creationReceipt();
            assertEquals(UploadOperationJournal.UNCERTAIN,unknown.state);
            assertEquals("upgrade_creation_review", unknown.reason);
            assertLegacyRow(f,local,geometry,"raw-226-line");
            endpoint.serveFeatures = true;
            assertTrue("The next complete search proves absence", flushBeforeReplacement(f));
            assertEquals(0,f.pending(f.layer));assertEquals(1,endpoint.mutations.size());
            assertTrue(endpoint.mutations.get(0).startsWith("POST "));
            assertHistoryFreeDurablePayload(f,endpoint.mutations.get(0),unknown.id,"create","raw-226-line");
            assertLegacyRow(f,42,geometry,"raw-226-line");
        }
    }
    @Test public void real226AcceptedPostWithTwoIdenticalCandidatesPicksStableIdAndNeverReposts() throws Exception {
        try(Endpoint endpoint=new Endpoint();Fixture f=new Fixture(endpoint,true,true)) {
            endpoint.resourceMetadata=lisaResourceMetadata().toString();endpoint.serveFeatures=true;
            long local=f.raw226Line("same-content-is-not-identity");f.reopenLayerFromSaved226Config();
            endpoint.remoteFeatures.put(91,accepted226Line(91,"same-content-is-not-identity"));
            endpoint.remoteFeatures.put(92,accepted226Line(92,"same-content-is-not-identity"));
            endpoint.partial = true;
            assertFalse(f.send()); assertFalse(f.send());
            assertTrue(endpoint.mutations.isEmpty());assertEquals(1,f.pending(f.layer));
            assertEquals(2,endpoint.remoteFeatures.size());
            byte[] geometry=GeoGeometryFactory.fromWKT("LINESTRING (1 2, 3 4)",GeoConstants.CRS_WEB_MERCATOR).toBlob();
            assertLegacyRow(f,local,geometry,"same-content-is-not-identity");
            String frozen=f.creationReceipt().payload;
            endpoint.partial = false;
            assertTrue(f.send()); assertTrue(f.send());
            assertTrue(endpoint.remoteFeatures.containsKey(91));
            assertTrue(endpoint.remoteFeatures.containsKey(92));
            assertTrue(endpoint.mutations.isEmpty());assertEquals(0,f.pending(f.layer));
            assertEquals(frozen,f.creationReceipt().payload);assertEquals(2,endpoint.remoteFeatures.size());
            assertEquals(UploadOperationJournal.CONFIRMED,f.creationReceipt().state);
            assertLegacyRow(f,91,geometry,"same-content-is-not-identity");
        }
    }
    @Test public void real226AutomaticAckPreservesAnEditMadeAfterTheFrozenRequest() throws Exception {
        try(Endpoint endpoint=new Endpoint();Fixture f=new Fixture(endpoint,true,true)) {
            endpoint.resourceMetadata=lisaResourceMetadata().toString();endpoint.serveFeatures=true;
            long local=f.raw226Line("frozen-before-review");f.reopenLayerFromSaved226Config();
            endpoint.remoteFeatures.put(91,accepted226Line(91,"frozen-before-review"));
            endpoint.partial = true;
            assertFalse(f.send()); String frozen=f.creationReceipt().payload;
            assertTrue(endpoint.mutations.isEmpty());
            f.layer.setSyncDirection(2);ContentValues later=new ContentValues();later.put("name","later-edit-kept");
            assertEquals(1,f.layer.updateAddChanges(later,local));f.layer.setSyncDirection(3);
            assertEquals(2,f.pending(f.layer)); endpoint.partial = false;
            assertTrue(f.send()); assertEquals(frozen,f.creationReceipt().payload);
            byte[] geometry=GeoGeometryFactory.fromWKT("LINESTRING (1 2, 3 4)",GeoConstants.CRS_WEB_MERCATOR).toBlob();
            assertLegacyRow(f,91,geometry,"later-edit-kept");

            assertTrue(f.send());assertEquals(0,f.pending(f.layer));assertEquals(1,endpoint.mutations.size());
            assertTrue(endpoint.mutations.get(0).startsWith("PUT "));
            assertEquals("later-edit-kept",new JSONObject(endpoint.mutations.get(0)
                    .substring(endpoint.mutations.get(0).indexOf('\n')+1)).getJSONObject("fields").getString("name"));
        }
    }
    @Test public void real226ReconciliationMovesPhotosWithFidAndRetainsTheirPendingUpload() throws Exception {
        try(Endpoint endpoint=new Endpoint();Fixture f=new Fixture(endpoint,true,true)) {
            endpoint.resourceMetadata=lisaResourceMetadata().toString();endpoint.serveFeatures=true;
            long local=f.raw226Line("old-point-with-photo");f.reopenLayerFromSaved226Config();
            File photos=new File(f.layer.getPath(),Long.toString(local));assertTrue(photos.mkdirs());
            byte[] original={2,2,6,0,1};Files.write(new File(photos,"10").toPath(),original);
            f.raw226Change(local,Constants.CHANGE_OPERATION_ATTACH,10,Constants.CHANGE_OPERATION_NEW);
            endpoint.remoteFeatures.put(91,accepted226Line(91,"old-point-with-photo"));
            assertFalse("Unresolved photo cannot be acknowledged", f.send());
            assertEquals(1,f.pending(f.layer));assertTrue(endpoint.mutations.isEmpty());
            assertArrayEquals(original,Files.readAllBytes(new File(f.layer.getPath(),"91/10").toPath()));
            try(Cursor queued=DatabaseContext.getDatabaseForLayer(f.layer,false).query(
                    f.layer.getChangeTableName(),null,null,null,null,null,null)) {
                assertTrue(queued.moveToFirst());assertEquals(91,queued.getLong(queued.getColumnIndexOrThrow(Constants.FIELD_FEATURE_ID)));
                assertEquals(10,queued.getLong(queued.getColumnIndexOrThrow(Constants.FIELD_ATTACH_ID)));assertFalse(queued.moveToNext());
            }
            assertEquals(UploadOperationJournal.CONFIRMED,f.creationReceipt().state);
        }
    }
    @Test public void real226DifferentOfficeValuesAreUntouchedAndLocalPhotoFollowsSeparateCopy() throws Exception {
        try(Endpoint endpoint=new Endpoint();Fixture f=new Fixture(endpoint,true,true)) {
            endpoint.resourceMetadata=lisaResourceMetadata().toString();endpoint.serveFeatures=true;
            long local=f.raw226Line("retained local offline edit");f.reopenLayerFromSaved226Config();
            File folder=new File(f.layer.getPath(),Long.toString(local));assertTrue(folder.mkdirs());
            byte[] photo={2,2,6,5,9};Files.write(new File(folder,"10").toPath(),photo);
            f.raw226Change(local,Constants.CHANGE_OPERATION_ATTACH,10,Constants.CHANGE_OPERATION_NEW);
            endpoint.remoteFeatures.put(91,accepted226Line(91,"older server value"));
            assertFalse("The original photo lacks metadata", f.send());
            assertEquals(1, f.pending(f.layer));
            assertEquals(1, endpoint.mutations.size());
            assertEquals(accepted226Line(91, "older server value"), endpoint.remoteFeatures.get(91));
            byte[] geometry=GeoGeometryFactory.fromWKT("LINESTRING (1 2, 3 4)",GeoConstants.CRS_WEB_MERCATOR).toBlob();
            assertLegacyRow(f,42,geometry,"retained local offline edit");
            assertArrayEquals(photo,Files.readAllBytes(new File(f.layer.getPath(),"42/10").toPath()));
            SQLiteDatabase db=DatabaseContext.getDatabaseForLayer(f.layer,false);
            try(Cursor count=db.rawQuery("SELECT count(*) FROM "+f.layer.getPath().getName(),null)) {
                assertTrue(count.moveToFirst());assertEquals(1,count.getInt(0));
            }
            try (Cursor queue = db.query(f.layer.getChangeTableName(),null,null,null,null,null,null)) {
                assertTrue(queue.moveToFirst());
                assertEquals(Constants.CHANGE_OPERATION_ATTACH,queue.getInt(queue.getColumnIndexOrThrow(Constants.FIELD_OPERATION)));
                assertEquals(42,queue.getLong(queue.getColumnIndexOrThrow(Constants.FIELD_FEATURE_ID)));
                assertEquals(10,queue.getLong(queue.getColumnIndexOrThrow(Constants.FIELD_ATTACH_ID)));
                assertFalse(queue.moveToNext());
            }
            assertFalse("A pending photo must not cause another copy", f.send());
            assertEquals(1,f.pending(f.layer));assertEquals(1,endpoint.mutations.size());
            assertTrue(endpoint.mutations.get(0).startsWith("POST "));
            assertEquals("retained local offline edit",new JSONObject(endpoint.mutations.get(0)
                    .substring(endpoint.mutations.get(0).indexOf('\n')+1)).getJSONObject("fields").getString("name"));
            assertEquals(1,endpoint.plainFeaturePosts.get());assertEquals(1,endpoint.featureWrites.get());
            assertLegacyRow(f,42,geometry,"retained local offline edit");
            assertArrayEquals(photo,Files.readAllBytes(new File(f.layer.getPath(),"42/10").toPath()));
            assertEquals(2, endpoint.remoteFeatures.size());
            assertEquals(accepted226Line(91, "older server value"), endpoint.remoteFeatures.get(91));
        }
    }
    @Test public void postPushRefreshUsesLocalLinkWhenRemoteIdIsOccupied() throws Exception {
        try (Endpoint endpoint = new Endpoint(); Fixture f = new Fixture(endpoint)) {
            endpoint.serveFeatures = true;
            endpoint.serverFilledName = "server-added-name";
            long local = f.savedLine(f.layer, false);
            SQLiteDatabase db = DatabaseContext.getDatabaseForLayer(f.layer, false);
            ContentValues occupied = new ContentValues();
            occupied.put("_id",42);
            occupied.put("name","unrelated cached object");
            occupied.put(Constants.FIELD_GEOM,GeoGeometryFactory.fromWKT(
                    "LINESTRING (8 9, 10 11)",GeoConstants.CRS_WEB_MERCATOR).toBlob());
            db.insertOrThrow(f.layerBasename,null,occupied);
            assertTrue(f.send());
            assertEquals(1,endpoint.featureWrites.get());
            assertEquals(0,f.pending(f.layer));
            try (Cursor row = db.query(f.layerBasename,new String[]{"_id","name"},null,null,null,null,"_id")) {
                assertTrue(row.moveToFirst()); assertEquals(42,row.getLong(0));
                assertEquals("unrelated cached object",row.getString(1));
                assertTrue(row.moveToNext()); assertEquals(local,row.getLong(0));
                assertEquals("server-added-name",row.getString(1));
                assertFalse(row.moveToNext());
            }
        }
    }

    @Test public void real226DifferentLocalTargetCannotBeMergedIntoTheNewCopy() throws Exception {
        try(Endpoint endpoint=new Endpoint();Fixture f=new Fixture(endpoint,true,true)) {
            endpoint.resourceMetadata=lisaResourceMetadata().toString();endpoint.serveFeatures=true;
            long local=f.raw226Line("local offline row");f.reopenLayerFromSaved226Config();
            byte[] otherGeometry=GeoGeometryFactory.fromWKT("LINESTRING (8 9, 10 11)",GeoConstants.CRS_WEB_MERCATOR).toBlob();
            ContentValues existing=new ContentValues();existing.put(Constants.FIELD_ID,91);existing.put("name","already cached server row");
            existing.put("created_at",1700000000000L);existing.put("created_by","old-client");
            existing.put("business_integer",0);existing.put(Constants.FIELD_GEOM,otherGeometry);
            SQLiteDatabase db=DatabaseContext.getDatabaseForLayer(f.layer,false);
            assertEquals(91,db.insertOrThrow(f.layer.getPath().getName(),null,existing));
            endpoint.remoteFeatures.put(91,accepted226Line(91,"server target"));
            assertTrue(f.send()); assertTrue(f.send());
            assertEquals(1,endpoint.mutations.size()); assertEquals(1,endpoint.plainFeaturePosts.get());
            assertEquals(0,f.pending(f.layer));
            assertEquals(UploadOperationJournal.CONFIRMED,f.creationReceipt().state);
            assertEquals(accepted226Line(91, "server target"), endpoint.remoteFeatures.get(91));
            byte[] geometry=GeoGeometryFactory.fromWKT("LINESTRING (1 2, 3 4)",GeoConstants.CRS_WEB_MERCATOR).toBlob();
            assertLegacyRow(f,42,geometry,"local offline row");
            assertLegacyRow(f,91,otherGeometry,"already cached server row");
            try(Cursor count=db.rawQuery("SELECT count(*) FROM "+f.layer.getPath().getName(),null)) {
                assertTrue(count.moveToFirst());assertEquals(2,count.getInt(0));
            }
        }
    }
    private static double[] transactionLineCoordinates(byte[] bytes) {
        assertEquals("Two XY vertices in OGC WKB",41,bytes.length);
        java.nio.ByteBuffer input=java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        assertEquals("Little endian OGC WKB",1,input.get());assertEquals("LineString type without SRID flags",2,input.getInt());
        assertEquals(2,input.getInt());double[] xy=new double[4];
        for(int i=0;i<xy.length;i++)xy[i]=input.getDouble();assertEquals(0,input.remaining());return xy;
    }
    private static void assertTransactionFeatureData(Endpoint endpoint,String name) throws Exception {
        JSONObject operation=endpoint.stagedOperation;assertNotNull(operation);
        assertEquals("feature.create",operation.getString("action"));
        JSONObject fields=operation.getJSONObject("fields");assertEquals(name,fields.getString("name"));
        assertEquals(4,fields.length());assertEquals(0,fields.getInt("business_integer"));
        assertEquals(0L,fields.getLong("business_long_null"));assertEquals(0d,fields.getDouble("business_real_null"),0d);
        for(String field:LISA_HISTORY_FIELDS)assertFalse("Transaction must omit server history: "+field,fields.has(field));
        byte[] bytes=android.util.Base64.decode(operation.getString("geom"),android.util.Base64.DEFAULT);
        double[] xy=transactionLineCoordinates(bytes);
        assertEquals(1d,xy[0],0d);assertEquals(2d,xy[1],0d);assertEquals(3d,xy[2],0d);assertEquals(4d,xy[3],0d);
    }
    @Test public void offlinePointAndPhotoSurviveBothLostRepliesAndTwoMorePasses() throws Exception {
        try (Endpoint endpoint = new Endpoint()) {
            endpoint.pointServer();
            endpoint.txMode = true;
            JSONObject meta = new JSONObject(endpoint.resourceMetadata);
            meta.getJSONObject("feature_layer").put("versioning",
                    new JSONObject().put("enabled", true).put("epoch", 4321));
            endpoint.resourceMetadata = meta.toString();
            try (Fixture f = new Fixture(endpoint, true, true)) {
                f.layer.fromJSON(f.layer.toJSON().put("ngw_version_major", 5).put("ngw_version_minor", 7)
                        .put(GeoConstants.GEOJSON_CRS, GeoConstants.CRS_WEB_MERCATOR));
                network.connected(false);
                seedPoints(f, 1, false);
                long last = ProjectSyncState.lastComplete(f.app, f.path);
                assertFalse(f.send());
                assertEquals(2, f.pending(f.layer));
                assertTrue(endpoint.transactionRequests.isEmpty());
                endpoint.dropTransactionCommitResponse = endpoint.losePhotoAck = true;
                endpoint.unavailableTransactionResults.set(1);
                network.connected(true);
                assertFalse(f.send());
                assertEquals(4321, new JSONObject(endpoint.allocationBody).getLong("epoch"));
                assertEquals(1, endpoint.transactionCommits.get());
                assertEquals(1, endpoint.remoteFeatures.size());
                assertEquals(2, f.pending(f.layer));
                f.reopenSavedLayer();
                assertFalse(f.send());
                assertEquals(1, endpoint.associations);
                assertEquals(1, f.pending(f.layer));
                f.reopenSavedLayer();
                endpoint.losePhotoAck = false;
                assertTrue(f.send());
                assertPairs(endpoint, f, 1);
                assertTrue(f.send());
                assertEquals(1, endpoint.transactionAllocations.get());
                assertEquals(1, endpoint.transactionCommits.get());
                assertEquals(0, endpoint.plainFeaturePosts.get());
                assertEquals(1, endpoint.associations);
                assertEquals(1, endpoint.remoteFeatures.size());
                assertArrayEquals(testJpeg(0), endpoint.photos.get(42));
                assertEquals(0, f.pending(f.layer));
                assertEquals(last, ProjectSyncState.lastComplete(f.app, f.path));
            }
        }
    }

    @Test public void firstCreationUsesTransactionAndRecoversLostReplyAfterReopen() throws Exception {
        for (boolean postgis : new boolean[]{true,false}) {
            try (Endpoint endpoint = new Endpoint(); Fixture f = new Fixture(endpoint)) {
                String cls = postgis ? "postgis_layer" : "vector_layer";
                endpoint.txMode = true;
                endpoint.resourceMetadata = new JSONObject()
                        .put("resource",new JSONObject().put("id",1329).put("cls",cls))
                        .put(cls,new JSONObject().put("srs",new JSONObject().put("id",3857)))
                        .put("feature_layer",new JSONObject().put("fields",new JSONArray()
                                .put(new JSONObject().put("keyname","name").put("datatype","STRING")))).toString();
                f.layer.fromJSON(f.layer.toJSON().put("ngw_version_major",5).put("ngw_version_minor",7)
                        .put(GeoConstants.GEOJSON_CRS,GeoConstants.CRS_WEB_MERCATOR)
                        .put("ngw_layer_type",postgis ? Connection.NGWResourceTypePostgisLayer
                                : Connection.NGWResourceTypeVectorLayer));
                f.savedLine(f.layer,false);
                endpoint.dropTransactionCommitResponse = true;
                endpoint.unavailableTransactionResults.set(1);
                assertFalse(f.send());
                assertEquals(1, f.pending(f.layer));
                assertEquals(1, endpoint.transactionCommits.get());
                assertEquals(1, endpoint.featureWrites.get());
                f.reopenSavedLayer();
                assertTrue(f.send());
                assertTrue(f.send());
                assertEquals(0, f.pending(f.layer));
                assertEquals(1, endpoint.transactionAllocations.get());
                assertEquals(1, endpoint.transactionStages.get());
                assertEquals(1, endpoint.transactionCommits.get());
                assertEquals(2, endpoint.transactionResultReads.get());
                assertEquals(0, endpoint.plainFeaturePosts.get());
                assertEquals(1, endpoint.remoteFeatures.size());
                assertEquals("field-line",new JSONObject(endpoint.remoteFeatures.get(42))
                        .getJSONObject("fields").getString("name"));
                assertNotNull(f.layer.getFeature(42));
                // After the line is acknowledged, lose the photo association reply too.
                endpoint.points = endpoint.serveFeatures = true; // enable the fixture attachment routes
                endpoint.losePhotoAck = true;
                File dir = new File(f.layer.getPath(),"42");
                assertTrue(dir.isDirectory() || dir.mkdirs());
                byte[] bytes = testJpeg(3);
                Files.write(new File(dir,"10000050").toPath(),bytes);
                AttachItem photo = new AttachItem("10000050","line.jpg","image/jpeg","field",bytes.length);
                Files.write(new File(dir,"meta.json").toPath(),
                        new JSONArray().put(photo.toJSON()).toString().getBytes(StandardCharsets.UTF_8));
                f.layer.addChange(42,10000050,Constants.CHANGE_OPERATION_NEW);
                assertFalse(f.send());
                assertEquals(1,endpoint.associations);
                f.reopenSavedLayer();
                endpoint.losePhotoAck = false;
                endpoint.missingPhotoList = true;
                assertFalse(f.send());
                assertEquals(1,f.pending(f.layer));
                assertArrayEquals(bytes,Files.readAllBytes(new File(dir,"10000050").toPath()));
                endpoint.missingPhotoList = false;
                assertTrue(f.send());
                assertTrue(f.send());
                assertEquals(1,endpoint.associations);
                assertEquals(0,f.pending(f.layer));
                assertArrayEquals(bytes,Files.readAllBytes(new File(dir,"142").toPath()));
            }
        }
    }

    @Test public void automatic226TransactionRecoversLostCommitAndFirstResultAfterLayerReloadWithGetOnly() throws Exception {
        try(Endpoint endpoint=new Endpoint();Fixture f=new Fixture(endpoint,true,true)) {
            endpoint.txMode=true;endpoint.resourceMetadata=lisaResourceMetadata().toString();
            long local=f.raw226Line("226 transaction lost responses");f.reopenLayerFromSaved226Config();
            assertFalse(f.send());assertTrue(endpoint.mutations.isEmpty());assertEquals(1,f.pending(f.layer));
            assertEquals("upgrade_creation_review", f.creationReceipt().reason);
            String operationId = f.creationReceipt().id; f.setCachedServerVersion(4);
            endpoint.serveFeatures = true;
            endpoint.dropTransactionCommitResponse=true;endpoint.unavailableTransactionResults.set(1);
            assertFalse("An unknown result keeps the local creation pending",f.send());
            assertEquals(1,f.pending(f.layer));assertEquals(1,endpoint.featureWrites.get());
            assertEquals(0,endpoint.plainFeaturePosts.get());assertEquals(1,endpoint.transactionAllocations.get());
            assertEquals(1,endpoint.transactionStages.get());assertEquals(1,endpoint.transactionCommits.get());
            assertEquals(1,endpoint.transactionResultReads.get());assertEquals(1,endpoint.remoteFeatures.size());
            assertTrue("A stale v4 config must discover the v5 server before reloading the layer",endpoint.versionReads.get()>0);
            assertTransactionFeatureData(endpoint,"226 transaction lost responses");
            byte[] geometry=GeoGeometryFactory.fromWKT("LINESTRING (1 2, 3 4)",GeoConstants.CRS_WEB_MERCATOR).toBlob();
            assertLegacyRow(f,local,geometry,"226 transaction lost responses");
            UploadTransactionJournal.Entry uncertain=UploadTransactionJournal.find(
                    DatabaseContext.getDatabaseForLayer(f.layer,false),f.layer.getPath().getName(),operationId);
            assertNotNull(uncertain);assertTrue(uncertain.commitStarted);assertEquals(501,uncertain.transactionId);
            assertEquals(UploadTransactionJournal.COMMIT_STARTED,uncertain.phase);
            String frozen=f.creationReceipt().payload;int requestsBeforeReload=endpoint.transactionRequests.size();
            f.reopenSavedLayer();
            assertTrue("The next pass only reads the stored transaction result",f.send());
            assertEquals(0,f.pending(f.layer));assertEquals(1,endpoint.featureWrites.get());
            assertEquals(1,endpoint.transactionAllocations.get());assertEquals(1,endpoint.transactionStages.get());
            assertEquals(1,endpoint.transactionCommits.get());assertEquals(2,endpoint.transactionResultReads.get());
            assertEquals(0,endpoint.plainFeaturePosts.get());assertEquals(1,endpoint.remoteFeatures.size());
            for(String request:endpoint.transactionRequests.subList(requestsBeforeReload,endpoint.transactionRequests.size()))
                assertTrue("No allocation, stage or commit can replay after restart",request.startsWith("GET "));
            assertEquals(frozen,f.creationReceipt().payload);assertEquals(UploadOperationJournal.CONFIRMED,f.creationReceipt().state);
            assertLegacyRow(f,42,geometry,"226 transaction lost responses");
        }
    }
    @Test public void automatic226ExternalPostgisWriteWithNotCommittedResultMatchesByReadAndNeverReplays() throws Exception {
        try(Endpoint endpoint=new Endpoint();Fixture f=new Fixture(endpoint,true,true)) {
            endpoint.txMode=true;endpoint.transactionNotCommitted=true;endpoint.serveFeatures=false;
            endpoint.resourceMetadata=lisaResourceMetadata().toString();
            long local=f.raw226Line("external PostGIS accepted once");f.reopenLayerFromSaved226Config();
            assertFalse(f.send());assertTrue(endpoint.mutations.isEmpty());
            f.setCachedServerVersion(); endpoint.serveFeatures=true;
            assertFalse(f.send());
            assertEquals(1,f.pending(f.layer));assertEquals(1,endpoint.featureWrites.get());
            assertEquals(1,endpoint.transactionCommits.get());assertEquals(1,endpoint.remoteFeatures.size());
            assertTransactionFeatureData(endpoint,"external PostGIS accepted once");
            String frozen=f.creationReceipt().payload;int requestsBeforeReload=endpoint.transactionRequests.size();
            endpoint.partial=true;
            f.reopenSavedLayer();assertFalse(f.send());
            assertEquals(1,f.pending(f.layer));assertEquals(1,endpoint.featureWrites.get());
            assertEquals(1,endpoint.transactionAllocations.get());assertEquals(1,endpoint.transactionStages.get());
            assertEquals(1,endpoint.transactionCommits.get());assertEquals(2,endpoint.transactionResultReads.get());
            assertEquals(0,endpoint.plainFeaturePosts.get());
            for(String request:endpoint.transactionRequests.subList(requestsBeforeReload,endpoint.transactionRequests.size()))
                assertTrue("NotCommitted is not permission to repeat an external write",request.startsWith("GET "));
            byte[] geometry=GeoGeometryFactory.fromWKT("LINESTRING (1 2, 3 4)",GeoConstants.CRS_WEB_MERCATOR).toBlob();
            assertLegacyRow(f,local,geometry,"external PostGIS accepted once");
            int mutationsBeforeSearch=endpoint.mutations.size();
            endpoint.partial=false;
            assertTrue(f.send()); assertTrue(f.send());
            assertEquals(3,endpoint.transactionResultReads.get());
            assertEquals(0,f.pending(f.layer));assertEquals(mutationsBeforeSearch,endpoint.mutations.size());
            assertEquals(1,endpoint.featureWrites.get());assertEquals(1,endpoint.transactionCommits.get());
            assertEquals(frozen,f.creationReceipt().payload);assertEquals(UploadOperationJournal.CONFIRMED,f.creationReceipt().state);
            assertLegacyRow(f,42,geometry,"external PostGIS accepted once");
        }
    }
    private void oldQueueBeforeReplacement(boolean legacyServer) throws Exception {
        try (Endpoint endpoint = new Endpoint(); Fixture f = new Fixture(endpoint, true, true)) {
            endpoint.resourceMetadata = lisaResourceMetadata(legacyServer).toString();
            f.layer.setSyncType(Constants.SYNC_ALL); f.layer.setSyncDirection(2);
            byte[] geometry = GeoGeometryFactory.fromWKT("LINESTRING (1 2, 3 4)",
                    GeoConstants.CRS_WEB_MERCATOR).toBlob();
            ContentValues row = new ContentValues(); row.put("name", "old-client-line");
            row.put("created_at", 1700000000000L); row.put("created_by", "old-client");
            row.putNull("updated_at"); row.putNull("updated_by");
            row.put("business_integer", 0); row.putNull("business_long_null"); row.putNull("business_real_null");
            row.put(Constants.FIELD_GEOM, geometry);
            long localId = f.layer.insertAddChanges(row);
            String createId = queuedOperationId(f);
            assertLegacyRow(f, localId, geometry, "old-client-line");
            // The queued row and old saved field configuration predate this client pass.
            f.layer.fromJSON(f.layer.toJSON());
            f.layer.setSyncDirection(3);
            assertTrue("The real rebuild gate must drain old edits before allowing replacement", flushBeforeReplacement(f));
            assertEquals(0L, f.pending(f.layer)); assertEquals(1, endpoint.mutations.size());
            assertHistoryFreeDurablePayload(f, endpoint.mutations.get(0), createId, "create", "old-client-line");
            assertLegacyRow(f, 42, geometry, "old-client-line");
            f.layer.setSyncDirection(2);
            ContentValues edit = new ContentValues(); edit.put("name", "old-client-updated");
            assertEquals(1, f.layer.updateAddChanges(edit, 42));
            String updateId = queuedOperationId(f); f.layer.setSyncDirection(3);
            assertTrue(flushBeforeReplacement(f));
            assertEquals(0L, f.pending(f.layer)); assertEquals(2, endpoint.mutations.size());
            assertTrue(endpoint.mutations.get(1).startsWith("PUT "));
            assertHistoryFreeDurablePayload(f, endpoint.mutations.get(1), updateId, "update", "old-client-updated");
            assertLegacyRow(f, 42, geometry, "old-client-updated");
        }
    }
    @Test public void oldFourFieldQueueDrainsBeforeNewSevenFieldLayerReplacement() throws Exception {
        oldQueueBeforeReplacement(false);
    }
    @Test public void oldFourFieldQueueAlsoDrainsBeforeServerStructureUpdate() throws Exception {
        oldQueueBeforeReplacement(true);
    }
    @Test public void lisaHistoryStaysLocalWhileCreateAndUpdateSendBusinessNumbersFromDurableSnapshots() throws Exception {
        try (Endpoint endpoint = new Endpoint(); Fixture f = new Fixture(endpoint, true)) {
            endpoint.resourceMetadata = lisaResourceMetadata().toString();
            f.layer.setSyncType(Constants.SYNC_ALL); f.layer.setSyncDirection(2);
            ContentValues row = new ContentValues(); row.put("name", "history-line");
            row.put("created_at", 1700000000000L); row.put("created_by", "server-created");
            row.putNull("updated_at"); row.putNull("deleted_at"); row.putNull("updated_by");
            row.putNull("deleted_by"); row.putNull("deletion_operation_id");
            row.put("business_integer", 0); row.putNull("business_long_null"); row.putNull("business_real_null");
            row.put(Constants.FIELD_GEOM, GeoGeometryFactory.fromWKT("LINESTRING (1 2, 3 4)",
                    GeoConstants.CRS_WEB_MERCATOR).toBlob());
            long localId = f.layer.insertAddChanges(row); assertTrue(localId >= 10000000);
            assertLocalHistoryAndNumbers(f, localId);
            String createOperationId = queuedOperationId(f);
            f.layer.setSyncDirection(3); assertTrue(f.layer.save());
            assertTrue("Ordinary local-changes delivery must create the feature", f.send());
            assertEquals(0, f.pending(f.layer)); assertEquals(1, endpoint.mutations.size());
            assertTrue("Authoritative resource metadata must be fetched", endpoint.resourceReads.get() >= 1);
            assertTrue(endpoint.mutations.get(0).startsWith("POST /api/resource/1329/feature/"));
            assertHistoryFreeDurablePayload(f, endpoint.mutations.get(0), createOperationId, "create", "history-line");
            assertLocalHistoryAndNumbers(f, 42);

            f.layer.setSyncDirection(2);
            ContentValues update = new ContentValues(); update.put("name", "history-line-updated");
            assertEquals(1, f.layer.updateAddChanges(update, 42));
            String updateOperationId = queuedOperationId(f);
            assertFalse("The update must have a distinct saved-edit identity", createOperationId.equals(updateOperationId));
            f.layer.setSyncDirection(3);
            int readsBeforeUpdate = endpoint.resourceReads.get();
            assertTrue("Ordinary local-changes delivery must update the feature", f.send());
            assertEquals(0, f.pending(f.layer)); assertEquals(2, endpoint.mutations.size());
            assertTrue("A new delivery pass must fetch its own resource proof",
                    endpoint.resourceReads.get() > readsBeforeUpdate);
            String updateRequestLine = endpoint.mutations.get(1).substring(0, endpoint.mutations.get(1).indexOf('\n'));
            String[] updateRequest = updateRequestLine.split(" ", 3);
            assertEquals(updateRequestLine, 3, updateRequest.length);
            assertEquals(updateRequestLine, "PUT", updateRequest[0]);
            assertEquals(updateRequestLine, "/api/resource/1329/feature/42", URI.create(updateRequest[1]).getPath());
            assertHistoryFreeDurablePayload(f, endpoint.mutations.get(1), updateOperationId, "update", "history-line-updated");
            assertLocalHistoryAndNumbers(f, 42);
        }
    }
    @Test public void auditCalendarSurvivesAutosaveAndUploadsTheSelectedDate() throws Exception {
        checkCalendarAutosaveAndUpload(true);
    }

    @Test public void standardCalendarSurvivesAutosaveAndUploadsTheSelectedDate() throws Exception {
        checkCalendarAutosaveAndUpload(false);
    }

    private void checkCalendarAutosaveAndUpload(boolean ngfp) throws Exception {
        LocalDate selected = LocalDate.of(2024, 2, 29);
        try (Endpoint endpoint = new Endpoint(); Fixture f = new Fixture(endpoint)) {
            assertNull("Use an isolated form workspace", FeatureFormDraftStore.load(f.app));
            endpoint.serveFeatures = true;
            f.layer.createField(new Field(GeoConstants.FTDate, "date_audit", "Дата аудита"));
            f.layer.setIsEditable(true);
            f.layer.setSyncType(Constants.SYNC_ALL);
            f.layer.setSyncDirection(3);
            assertTrue(f.layer.save());
            GeoGeometry geometry = GeoGeometryFactory.fromWKT("LINESTRING (1 2, 3 4)",
                    GeoConstants.CRS_WEB_MERCATOR);
            Intent intent = new Intent(f.app, ngfp ? FormBuilderModifyAttributesActivity.class
                    : ModifyAttributesActivity.class)
                    .putExtra(ConstantsUI.KEY_LAYER_ID, f.layer.getId())
                    .putExtra(ConstantsUI.KEY_FEATURE_ID, (long) Constants.NOT_FOUND)
                    .putExtra(ConstantsUI.KEY_GEOMETRY, geometry)
                    .putExtra(ConstantsUI.KEY_GEOMETRY_CHANGED, true);
            File form = null;
            File meta = null;
            try {
                if (ngfp) {
                    form = File.createTempFile("audit-date-form", ".json", f.app.getCacheDir());
                    meta = File.createTempFile("audit-date-meta", ".json", f.app.getCacheDir());
                    String layout = "[{\"type\":\"date_time\",\"attributes\":"
                            + "{\"field\":\"date_audit\",\"date_type\":0,\"datetime\":null,\"last\":false}}]";
                    Files.write(form.toPath(), layout.getBytes(StandardCharsets.UTF_8));
                    Files.write(meta.toPath(), "{}".getBytes(StandardCharsets.UTF_8));
                    intent.putExtra(ConstantsUI.KEY_FORM_PATH, form).putExtra(ConstantsUI.KEY_META_PATH, meta);
                }
                try (ActivityScenario<ModifyAttributesActivity> scenario = ActivityScenario.launch(intent)) {
                    scenario.onActivity(activity -> {
                        DatePickerDialog picker = openAuditCalendar(activity);
                        picker.updateDate(selected.getYear(), selected.getMonthValue() - 1,
                                selected.getDayOfMonth());
                    });
                    // The production checkpoint runs every 3 seconds while a new form is open.
                    Thread.sleep(6500);
                    FeatureFormDraftStore.Snapshot draft = FeatureFormDraftStore.load(f.app);
                    assertNotNull("A real draft checkpoint must have happened", draft);
                    assertEquals(f.layer.getId(), draft.layerId);
                    assertEquals(0, endpoint.featureWrites.get());
                    scenario.onActivity(activity -> {
                        DatePickerDialog picker = auditCalendar(activity);
                        assertTrue("Draft checkpoint must leave the calendar open", picker.isShowing());
                        assertEquals(selected.getDayOfMonth(), picker.getDatePicker().getDayOfMonth());
                        picker.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
                    });
                    InstrumentationRegistry.getInstrumentation().waitForIdleSync();
                    scenario.onActivity(activity -> assertEquals(selected, auditDate(activity)));
                    scenario.recreate();
                    scenario.onActivity(activity -> {
                        assertEquals(selected, auditDate(activity));
                        DatePickerDialog picker = openAuditCalendar(activity);
                        picker.updateDate(2024, 2, 1);
                        picker.getButton(DialogInterface.BUTTON_NEGATIVE).performClick();
                    });
                    InstrumentationRegistry.getInstrumentation().waitForIdleSync();
                    scenario.onActivity(activity -> {
                        assertEquals(selected, auditDate(activity));
                        activity.findViewById(com.nextgis.maplibui.R.id.form_save).performClick();
                    });
                    long deadline = android.os.SystemClock.elapsedRealtime() + 15000;
                    while (FeatureFormDraftStore.load(f.app) != null
                            && android.os.SystemClock.elapsedRealtime() < deadline) Thread.sleep(50);
                    assertNull("Form Save must complete", FeatureFormDraftStore.load(f.app));
                }
                f.awaitSent(f.layer);
                assertEquals(1, endpoint.featureWrites.get());
                URL readback = URI.create(endpoint.url() + "/api/resource/1329/feature/42").toURL();
                try (InputStream response = readback.openStream()) {
                    JSONObject feature = new JSONObject(new String(response.readAllBytes(), StandardCharsets.UTF_8));
                    assertEquals(selected.toString(), feature.getJSONObject("fields").getString("date_audit"));
                }
            } finally {
                FeatureFormDraftStore.clear(f.app);
                if (form != null) Files.deleteIfExists(form.toPath());
                if (meta != null) Files.deleteIfExists(meta.toPath());
            }
        }
    }

    private static IControl auditDateControl(ModifyAttributesActivity activity) {
        try {
            java.lang.reflect.Field fields = ModifyAttributesActivity.class.getDeclaredField("mFields");
            fields.setAccessible(true);
            Object control = ((Map<?, ?>) fields.get(activity)).get("date_audit");
            assertNotNull("The form must bind its actual DATE control", control);
            return (IControl) control;
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    private static DatePickerDialog openAuditCalendar(ModifyAttributesActivity activity) {
        assertTrue(((View) auditDateControl(activity)).performClick());
        DatePickerDialog picker = auditCalendar(activity);
        assertTrue(picker.isShowing());
        return picker;
    }

    private static DatePickerDialog auditCalendar(ModifyAttributesActivity activity) {
        IControl control = auditDateControl(activity);
        try {
            java.lang.reflect.Field dialog = control.getClass().getDeclaredField("datePickerDialog");
            dialog.setAccessible(true);
            return (DatePickerDialog) dialog.get(control);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    private static LocalDate auditDate(ModifyAttributesActivity activity) {
        long millis = (Long) auditDateControl(activity).getValue();
        return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate();
    }

    @Test public void savingLineUploadsImmediatelyEvenWhenFullAutoSyncIsDisabledWithoutChangingTime() throws Exception {
        try (Endpoint endpoint = new Endpoint(); Fixture f = new Fixture(endpoint)) {
            long before = ProjectSyncState.lastComplete(f.app, f.path);
            f.savedLine(f.layer, true); f.awaitSent(f.layer);
            assertFalse(ContentResolver.getSyncAutomatically(f.account, f.app.getAuthority()));
            assertEquals(before, ProjectSyncState.lastComplete(f.app, f.path));
            assertTrue(endpoint.mutations.get(0).startsWith("POST /api/resource/1329/feature/"));
            assertTrue(endpoint.mutations.get(0).contains("LINESTRING"));
            assertEquals(42, f.layer.getFeature(42).getId());
        }
    }
    @Test public void offlineAndRejectedRequestKeepLineUntilRetryThenUpdateAndDeleteAreDelivered() throws Exception {
        try (Endpoint endpoint = new Endpoint(); Fixture f = new Fixture(endpoint)) {
            f.savedLine(f.layer, false); long before = ProjectSyncState.lastComplete(f.app, f.path);
            network.connected(false); assertFalse(f.send()); assertEquals(1, f.pending(f.layer)); assertTrue(endpoint.mutations.isEmpty());
            // A definite rejection can be retried; an ambiguous 5xx requires reconciliation.
            network.connected(true); endpoint.status = 403;
            assertFalse(f.send()); assertEquals(1, f.pending(f.layer));
            endpoint.status = 200; assertTrue(f.send()); assertEquals(0, f.pending(f.layer));
            f.layer.setSyncDirection(2);
            ContentValues update = new ContentValues(); update.put("name", "changed");
            assertEquals(1, f.layer.updateAddChanges(update, 42)); f.layer.setSyncDirection(3);
            assertTrue(f.send()); assertEquals(0, f.pending(f.layer));
            f.layer.setSyncDirection(2); assertEquals(1, f.layer.deleteAddChanges(42)); f.layer.setSyncDirection(3);
            assertTrue(f.send()); assertEquals(0, f.pending(f.layer));
            assertTrue(endpoint.mutations.stream().anyMatch(s -> s.startsWith("PUT ") && s.contains("changed")));
            assertTrue(endpoint.mutations.stream().anyMatch(s -> s.startsWith("DELETE ")));
            assertEquals(before, ProjectSyncState.lastComplete(f.app, f.path));
        }
    }
    @Test public void temporaryDraftDoesNotUploadUntilSaved() throws Exception {
        try (Endpoint endpoint = new Endpoint(); Fixture f = new Fixture(endpoint)) {
            long id = f.savedLine(f.layer, false); f.layer.setFeatureTempFlag(id, true);
            assertTrue(f.send()); assertTrue(endpoint.mutations.isEmpty());
            f.layer.setFeatureTempFlag(id, false); f.awaitSent(f.layer);
            assertEquals(1, endpoint.mutations.stream().filter(s -> s.startsWith("POST ")).count());
        }
    }
    @Test public void commitDuringRunningDeliveryQueuesAnotherPassAndBothLinesReachServer() throws Exception {
        try (Endpoint endpoint = new Endpoint(); Fixture f = new Fixture(endpoint)) {
            long before = ProjectSyncState.lastComplete(f.app, f.path);
            endpoint.holdRead = true;
            try {
                f.savedLine(f.layer, true);
                assertTrue(endpoint.readEntered.await(30, TimeUnit.SECONDS));
                f.savedLine(f.layer, true);
                boolean following = false; long deadline = android.os.SystemClock.elapsedRealtime() + 10000;
                while (!following && android.os.SystemClock.elapsedRealtime() < deadline) {
                    following = WorkManager.getInstance(f.app).getWorkInfosByTag("local-changes-upload")
                            .get(5, TimeUnit.SECONDS).stream().anyMatch(w -> w.getState() == androidx.work.WorkInfo.State.BLOCKED);
                    if (!following) Thread.sleep(100);
                }
                assertTrue("A commit while the real HTTP pass runs must retain a following job", following);
            } finally { endpoint.releaseRead.countDown(); }
            f.awaitSent(f.layer);
            assertEquals(2, endpoint.mutations.stream().filter(s -> s.startsWith("POST ")).count());
            assertNotNull(f.layer.getFeature(42)); assertNotNull(f.layer.getFeature(43));
            assertEquals(before, ProjectSyncState.lastComplete(f.app, f.path));
        }
    }
    @Test public void backgroundProjectWithEqualLayerPathUploadsItsOwnGeometry() throws Exception {
        try (Endpoint endpoint = new Endpoint(); Fixture f = new Fixture(endpoint)) {
            f.savedLine(f.layer, false);
            CollectorProjectRegistry.ProjectInfo project = CollectorProjectRegistry.createLocalProject(f.app, "Delivery background fixture");
            assertNotNull(project);
            MapDrawable background = new MapDrawable(android.graphics.Bitmap.createBitmap(1,1,android.graphics.Bitmap.Config.ARGB_8888),
                    f.app, new File(project.getMapPath(), project.getMapName() + Constants.MAP_EXT), f.app.getLayerFactory(), false);
            try {
                background.setName(project.getName()); NGWVectorLayerUI own = f.create(background);
                try (SyncWorkspaceSession session = new SyncWorkspaceSession(background); SyncWorkspaceSession.Scope ignored = session.enter()) {
                    f.savedLine(own, false); background.save();
                }
                background.closeSyncWorkspace();
                assertTrue(LocalChangesWorker.uploadProject(f.app, project.getMapPath()));
                assertSame(f.map, f.app.getMap()); assertSame(f.map, MapBase.getActiveInstance());
                assertEquals("The open project's identical layer must stay pending", 1, f.pending(f.layer));
                assertEquals(1, endpoint.mutations.stream().filter(s -> s.startsWith("POST ")).count());
                assertEquals(0, ProjectSyncState.lastComplete(f.app, project.getMapPath()));
            } finally {
                background.closeSyncWorkspace();
                FileUtil.deleteRecursive(new File(project.getMapPath()));
                if (f.registryBefore == null) f.registry.delete(); else Files.write(f.registry.toPath(), f.registryBefore);
            }
        }
    }
}
