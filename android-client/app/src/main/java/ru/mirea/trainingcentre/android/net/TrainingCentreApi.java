package ru.mirea.trainingcentre.android.net;

import java.util.List;

import okhttp3.MultipartBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Headers;
import retrofit2.http.Multipart;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Part;
import retrofit2.http.Path;
import retrofit2.http.Query;
import ru.mirea.trainingcentre.android.model.ApiModels;

/**
 * Retrofit-контракт REST API «Центра обучения» из КР №3.
 *
 * <p>Все endpoint-методы собраны в одном интерфейсе, чтобы контракт Android-клиента
 * было проще сверять со Swagger/OpenAPI backend.</p>
 */
public interface TrainingCentreApi {
    @POST("auth/login")
    Call<ApiModels.AuthResponse> login(@Body ApiModels.LoginRequest request);

    @POST("auth/refresh")
    Call<ApiModels.AuthResponse> refresh(@Body ApiModels.RefreshRequest request);

    @POST("auth/logout")
    Call<Void> logout(@Body ApiModels.RefreshRequest request);

    @POST("auth/change-password")
    Call<Void> changePassword(@Body ApiModels.ChangePasswordRequest request);

    @POST("auth/change-initial-password")
    Call<Void> changeInitialPassword(@Body ApiModels.InitialPasswordChangeRequest request);

    @GET("auth/me")
    Call<ApiModels.CurrentUser> me();

    @GET("analytics/summary")
    Call<ApiModels.Analytics> analytics();

    @GET("applications")
    Call<ApiModels.PageResponse<ApiModels.Application>> applications(
            @Query("q") String query,
            @Query("page") int page,
            @Query("size") int size,
            @Query("sort") String sort
    );

    @GET("applications/{id}")
    Call<ApiModels.Application> application(@Path("id") String id);

    @POST("applications")
    Call<ApiModels.Application> createApplication(@Body ApiModels.ApplicationRequest request);

    @PUT("applications/{id}")
    Call<ApiModels.Application> updateApplication(@Path("id") String id,
                                                  @Body ApiModels.ApplicationRequest request);

    @DELETE("applications/{id}")
    Call<ApiModels.Application> archiveApplication(@Path("id") String id);

    @POST("applications/{id}/restore")
    Call<ApiModels.Application> restoreApplication(@Path("id") String id);

    @Headers("X-Confirm-Delete: DELETE")
    @DELETE("applications/{id}/permanent")
    Call<Void> permanentDeleteApplication(@Path("id") String id);

    @POST("applications/bulk")
    Call<ApiModels.BulkResult> bulk(@Body ApiModels.BulkRequest request);

    @GET("applications/export")
    Call<ResponseBody> exportApplications(@Query("q") String query);

    @Multipart
    @POST("applications/import/preview")
    Call<ApiModels.ImportPreview> previewImport(
            @Query("mode") ApiModels.ImportMode mode,
            @Part MultipartBody.Part file
    );

    @Multipart
    @POST("applications/import/apply")
    Call<ApiModels.ImportResult> applyImport(
            @Query("mode") ApiModels.ImportMode mode,
            @Part MultipartBody.Part file
    );

    @GET("applications/{applicationId}/notes")
    Call<List<ApiModels.Note>> notes(@Path("applicationId") String applicationId);

    @POST("applications/{applicationId}/notes")
    Call<ApiModels.Note> createNote(@Path("applicationId") String applicationId,
                                    @Body ApiModels.NoteRequest request);

    @PUT("applications/{applicationId}/notes/{noteId}")
    Call<ApiModels.Note> updateNote(@Path("applicationId") String applicationId,
                                    @Path("noteId") String noteId,
                                    @Body ApiModels.NoteRequest request);

    @DELETE("applications/{applicationId}/notes/{noteId}")
    Call<Void> deleteNote(@Path("applicationId") String applicationId,
                          @Path("noteId") String noteId);

    @GET("courses")
    Call<List<ApiModels.Course>> courses(@Query("activeOnly") boolean activeOnly);

    @POST("courses")
    Call<ApiModels.Course> createCourse(@Body ApiModels.CourseRequest request);

    @PUT("courses/{id}")
    Call<ApiModels.Course> updateCourse(@Path("id") String id,
                                        @Body ApiModels.CourseRequest request);

    @PATCH("courses/{id}/active")
    Call<ApiModels.Course> setCourseActive(@Path("id") String id,
                                           @Query("active") boolean active,
                                           @Query("version") long version);

    @GET("admin/users")
    Call<ApiModels.PageResponse<ApiModels.User>> users(@Query("page") int page,
                                                        @Query("size") int size,
                                                        @Query("sort") String sort);

    @POST("admin/users")
    Call<ApiModels.User> createUser(@Body ApiModels.CreateUserRequest request);

    @PUT("admin/users/{id}")
    Call<ApiModels.User> updateUser(@Path("id") String id,
                                    @Body ApiModels.UpdateUserRequest request);

    @POST("admin/users/{id}/reset-password")
    Call<Void> resetUserPassword(@Path("id") String id,
                                 @Body ApiModels.ResetPasswordRequest request);

    @GET("admin/audit")
    Call<ApiModels.PageResponse<ApiModels.Audit>> audit(@Query("q") String query,
                                                         @Query("page") int page,
                                                         @Query("size") int size,
                                                         @Query("sort") String sort);
}
