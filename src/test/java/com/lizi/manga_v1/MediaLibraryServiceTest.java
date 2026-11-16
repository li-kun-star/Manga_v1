package com.lizi.manga_v1;

import com.lizi.manga_v1.Exception.BusinessException;
import com.lizi.manga_v1.annotation.RequireAdmin;
import com.lizi.manga_v1.annotation.RequireLogin;
import com.lizi.manga_v1.common.PageResult;
import com.lizi.manga_v1.constant.LikeTargetType;
import com.lizi.manga_v1.controller.AdminMediaController;
import com.lizi.manga_v1.controller.FreehandController;
import com.lizi.manga_v1.controller.ImageController;
import com.lizi.manga_v1.entity.Category;
import com.lizi.manga_v1.entity.Freehand;
import com.lizi.manga_v1.entity.Image;
import com.lizi.manga_v1.entity.User;
import com.lizi.manga_v1.mapper.FreehandCategoryMapper;
import com.lizi.manga_v1.mapper.FreehandMapper;
import com.lizi.manga_v1.mapper.ActivitySubmissionMapper;
import com.lizi.manga_v1.mapper.ActivityVoteMapper;
import com.lizi.manga_v1.mapper.ImageCategoryMapper;
import com.lizi.manga_v1.mapper.ImageMapper;
import com.lizi.manga_v1.mapper.LikeRecordMapper;
import com.lizi.manga_v1.mapper.UserMapper;
import com.lizi.manga_v1.model.dto.CategoryDTO;
import com.lizi.manga_v1.model.dto.FreehandQueryDTO;
import com.lizi.manga_v1.model.dto.FreehandUpdateDTO;
import com.lizi.manga_v1.model.dto.ImageQueryDTO;
import com.lizi.manga_v1.model.dto.ImageUpdateDTO;
import com.lizi.manga_v1.model.vo.CategoryVO;
import com.lizi.manga_v1.model.vo.FreehandVO;
import com.lizi.manga_v1.model.vo.ImageVO;
import com.lizi.manga_v1.model.vo.UserVO;
import com.lizi.manga_v1.service.FreehandCategoryService;
import com.lizi.manga_v1.service.ImageCategoryService;
import com.lizi.manga_v1.service.impl.FreehandCategoryServiceImpl;
import com.lizi.manga_v1.service.impl.FreehandServiceImpl;
import com.lizi.manga_v1.service.impl.ImageCategoryServiceImpl;
import com.lizi.manga_v1.service.impl.ImageServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;

import jakarta.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import static com.lizi.manga_v1.constant.RedisConstants.USER_LOGIN_STATE;

@ExtendWith(MockitoExtension.class)
class MediaLibraryServiceTest {

    @Mock
    private ImageMapper imageMapper;

    @Mock
    private FreehandMapper freehandMapper;

    @Mock
    private UserMapper userMapper;

    @Mock
    private LikeRecordMapper likeRecordMapper;

    @Mock
    private ActivityVoteMapper activityVoteMapper;

    @Mock
    private ActivitySubmissionMapper activitySubmissionMapper;

    @Mock
    private ImageCategoryMapper imageCategoryMapper;

    @Mock
    private FreehandCategoryMapper freehandCategoryMapper;

    @Mock
    private ImageCategoryService imageCategoryService;

    @Mock
    private FreehandCategoryService freehandCategoryService;

    @Mock
    private S3Client s3Client;

    @InjectMocks
    private ImageServiceImpl imageService;

    @InjectMocks
    private FreehandServiceImpl freehandService;

    @InjectMocks
    private ImageCategoryServiceImpl imageCategoryServiceImpl;

    @InjectMocks
    private FreehandCategoryServiceImpl freehandCategoryServiceImpl;

    @Test
    void imageListQueriesWholeSiteWithoutUserScope() {
        ImageQueryDTO query = new ImageQueryDTO();
        query.setCategoryId(5L);
        query.setPageNum(2);
        query.setPageSize(12);
        Image image = new Image();
        image.setId(8L);
        when(imageMapper.list(5L, 12, 12, "latest")).thenReturn(List.of(image));
        when(imageMapper.count(5L)).thenReturn(21L);

        PageResult<ImageVO> result = imageService.list(query, new MockHttpServletRequest());

        assertEquals(21L, result.getTotal());
        assertEquals(8L, result.getList().getFirst().getId());
        verify(imageMapper).list(5L, 12, 12, "latest");
    }

    @Test
    void imageDetailIsGlobalAndIncludesUploader() {
        Image image = new Image();
        image.setId(8L);
        image.setUserId(3L);
        User user = new User();
        user.setId(3L);
        user.setNickname("栗子");
        when(imageMapper.getById(8L)).thenReturn(image);
        when(userMapper.getById(3L)).thenReturn(user);

        ImageVO result = imageService.getById(8L, new MockHttpServletRequest());

        assertEquals(8L, result.getId());
        assertEquals("栗子", result.getUploader().getNickname());
    }

    @Test
    void freehandListQueriesWholeSiteWithoutUserScope() {
        FreehandQueryDTO query = new FreehandQueryDTO();
        query.setCategoryId(7L);
        query.setPageSize(12);
        Freehand freehand = new Freehand();
        freehand.setId(5L);
        when(freehandMapper.list(7L, 0, 12, "latest")).thenReturn(List.of(freehand));
        when(freehandMapper.count(7L)).thenReturn(1L);

        PageResult<FreehandVO> result = freehandService.list(query, new MockHttpServletRequest());

        assertEquals(1L, result.getTotal());
        assertEquals(5L, result.getList().getFirst().getId());
        verify(freehandMapper).list(7L, 0, 12, "latest");
    }

    @Test
    void usedCategoryListsComeFromCategoryTable() {
        Category imageCategory = new Category();
        imageCategory.setId(1L);
        imageCategory.setName("landscape");
        Category freehandCategory = new Category();
        freehandCategory.setId(2L);
        freehandCategory.setName("sketch");
        when(imageCategoryMapper.listUsed()).thenReturn(List.of(imageCategory));
        when(freehandCategoryMapper.listUsed()).thenReturn(List.of(freehandCategory));

        List<CategoryVO> images = imageCategoryServiceImpl.listUsed();
        List<CategoryVO> freehands = freehandCategoryServiceImpl.listUsed();

        assertEquals(1L, images.getFirst().getId());
        assertEquals("landscape", images.getFirst().getName());
        assertEquals(2L, freehands.getFirst().getId());
        assertEquals("sketch", freehands.getFirst().getName());
    }

    @Test
    void resolveOrCreateReusesExistingCategory() {
        Category category = new Category();
        category.setId(9L);
        category.setName("sketch");
        when(imageCategoryMapper.getByName("sketch")).thenReturn(category);

        CategoryVO result = imageCategoryServiceImpl.resolveOrCreate(" sketch ");

        assertEquals(9L, result.getId());
        assertEquals("sketch", result.getName());
        verify(imageCategoryMapper, never()).add(any());
    }

    @Test
    void resolveOrCreateCreatesMissingCategory() {
        when(imageCategoryMapper.getByName("new")).thenReturn(null);
        doAnswer(invocation -> {
            Category category = invocation.getArgument(0);
            category.setId(11L);
            return 1;
        }).when(imageCategoryMapper).add(any(Category.class));

        CategoryVO result = imageCategoryServiceImpl.resolveOrCreate("new");

        assertEquals(11L, result.getId());
        assertEquals("new", result.getName());
    }

    @Test
    void deleteRejectsCategoryInUse() {
        Category category = new Category();
        category.setId(3L);
        category.setName("portrait");
        when(imageCategoryMapper.getById(3L)).thenReturn(category);
        when(imageMapper.countByCategoryId(3L)).thenReturn(2L);

        BusinessException error = assertThrows(BusinessException.class,
                () -> imageCategoryServiceImpl.delete(3L));

        assertTrue(error.getMessage().contains("正在使用"));
        verify(imageCategoryMapper, never()).deleteById(3L);
    }

    @Test
    void largePageNumbersUsePositiveLongOffsets() {
        ImageQueryDTO imageQuery = new ImageQueryDTO();
        imageQuery.setPageNum(Integer.MAX_VALUE);
        imageQuery.setPageSize(100);
        FreehandQueryDTO freehandQuery = new FreehandQueryDTO();
        freehandQuery.setPageNum(Integer.MAX_VALUE);
        freehandQuery.setPageSize(100);
        when(imageMapper.list(null, 214748364600L, 100, "latest")).thenReturn(List.of());
        when(imageMapper.count(null)).thenReturn(0L);
        when(freehandMapper.list(null, 214748364600L, 100, "latest")).thenReturn(List.of());
        when(freehandMapper.count(null)).thenReturn(0L);

        imageService.list(imageQuery, new MockHttpServletRequest());
        freehandService.list(freehandQuery, new MockHttpServletRequest());

        verify(imageMapper).list(null, 214748364600L, 100, "latest");
        verify(freehandMapper).list(null, 214748364600L, 100, "latest");
    }

    @Test
    void listSortMapsLikesAndFallsBackToLatest() {
        ImageQueryDTO unknownSort = new ImageQueryDTO();
        unknownSort.setSort("hot");
        when(imageMapper.list(null, 0L, 10, "latest")).thenReturn(List.of());
        when(imageMapper.count(null)).thenReturn(0L);
        imageService.list(unknownSort, new MockHttpServletRequest());

        FreehandQueryDTO likesSort = new FreehandQueryDTO();
        likesSort.setSort("likes");
        when(freehandMapper.list(null, 0L, 10, "likes")).thenReturn(List.of());
        when(freehandMapper.count(null)).thenReturn(0L);
        freehandService.list(likesSort, new MockHttpServletRequest());

        verify(imageMapper).list(null, 0L, 10, "latest");
        verify(freehandMapper).list(null, 0L, 10, "likes");
    }

    @Test
    void categoriesRejectUrlReservedCharactersBeforeUpload() {
        UserVO user = new UserVO();
        user.setId(3L);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.getSession().setAttribute(USER_LOGIN_STATE, user);

        for (String category : List.of("bad#name", "bad?name")) {
            BusinessException imageError = assertThrows(BusinessException.class,
                    () -> imageService.add(null, category, request));
            BusinessException freehandError = assertThrows(BusinessException.class,
                    () -> freehandService.add(null, category, request));
            assertTrue(imageError.getMessage().contains("类别不能包含"));
            assertTrue(freehandError.getMessage().contains("类别不能包含"));
        }
    }

    @Test
    void listsArePublicButDetailsAndWritesRequireLogin() throws NoSuchMethodException {
        assertFalse(ImageController.class.isAnnotationPresent(RequireLogin.class));
        assertFalse(FreehandController.class.isAnnotationPresent(RequireLogin.class));
        assertFalse(ImageController.class.getDeclaredMethod("list", ImageQueryDTO.class, HttpServletRequest.class)
                .isAnnotationPresent(RequireLogin.class));
        assertFalse(FreehandController.class.getDeclaredMethod("list", FreehandQueryDTO.class, HttpServletRequest.class)
                .isAnnotationPresent(RequireLogin.class));
        assertFalse(ImageController.class.getDeclaredMethod("categories")
                .isAnnotationPresent(RequireLogin.class));
        assertFalse(FreehandController.class.getDeclaredMethod("categories")
                .isAnnotationPresent(RequireLogin.class));
        assertTrue(ImageController.class.getDeclaredMethod("getById", Long.class, HttpServletRequest.class)
                .isAnnotationPresent(RequireLogin.class));
        assertTrue(FreehandController.class.getDeclaredMethod("getById", Long.class, HttpServletRequest.class)
                .isAnnotationPresent(RequireLogin.class));
        for (Class<?> controller : List.of(ImageController.class, FreehandController.class)) {
            for (Method method : controller.getDeclaredMethods()) {
                if (List.of("add", "update", "delete").contains(method.getName())) {
                    assertTrue(method.isAnnotationPresent(RequireLogin.class),
                            controller.getSimpleName() + "." + method.getName() + " 必须登录");
                }
            }
        }
    }

    @Test
    void categoryWritesRequireLoginOrAdmin() throws NoSuchMethodException {
        for (Class<?> controller : List.of(ImageController.class, FreehandController.class)) {
            assertTrue(controller.getDeclaredMethod("addCategory", CategoryDTO.class)
                    .isAnnotationPresent(RequireLogin.class));
            assertTrue(controller.getDeclaredMethod("allCategories")
                    .isAnnotationPresent(RequireAdmin.class));
            assertTrue(controller.getDeclaredMethod("updateCategory", Long.class, CategoryDTO.class)
                    .isAnnotationPresent(RequireAdmin.class));
            assertTrue(controller.getDeclaredMethod("deleteCategory", Long.class)
                    .isAnnotationPresent(RequireAdmin.class));
        }
    }

    @Test
    void adminMediaControllerIsAdminOnly() {
        assertTrue(AdminMediaController.class.isAnnotationPresent(RequireAdmin.class));
    }

    @Test
    void adminUpdatesCategoryOfAnyMedia() {
        CategoryVO imageCategory = new CategoryVO();
        imageCategory.setId(12L);
        imageCategory.setName("cover");
        when(imageCategoryService.resolveOrCreate("cover")).thenReturn(imageCategory);
        when(imageMapper.updateCategoryByAdmin(7L, 12L)).thenReturn(1);

        ImageUpdateDTO imageUpdate = new ImageUpdateDTO();
        imageUpdate.setCategory("cover");
        imageService.updateCategoryByAdmin(7L, imageUpdate);

        CategoryVO freehandCategory = new CategoryVO();
        freehandCategory.setId(13L);
        freehandCategory.setName("sketch");
        when(freehandCategoryService.resolveOrCreate("sketch")).thenReturn(freehandCategory);
        when(freehandMapper.updateCategoryByAdmin(8L, 13L)).thenReturn(1);

        FreehandUpdateDTO freehandUpdate = new FreehandUpdateDTO();
        freehandUpdate.setCategory("sketch");
        freehandService.updateCategoryByAdmin(8L, freehandUpdate);

        verify(imageMapper).updateCategoryByAdmin(7L, 12L);
        verify(freehandMapper).updateCategoryByAdmin(8L, 13L);
    }

    @Test
    void adminDeleteRemovesAnyMediaAndLikes() {
        ReflectionTestUtils.setField(imageService, "url", "https://cdn.example.com");
        ReflectionTestUtils.setField(freehandService, "url", "https://cdn.example.com");

        Image image = new Image();
        image.setId(7L);
        image.setUrl("https://cdn.example.com/image/3/a.webp");
        when(imageMapper.getById(7L)).thenReturn(image);

        Freehand freehand = new Freehand();
        freehand.setId(8L);
        freehand.setUrl("https://cdn.example.com/freehand/3/b.webp");
        when(freehandMapper.getById(8L)).thenReturn(freehand);

        imageService.deleteByAdmin(7L);
        freehandService.deleteByAdmin(8L);

        verify(imageMapper).deleteById(7L);
        verify(likeRecordMapper).deleteByTarget(LikeTargetType.IMAGE.getCode(), 7L);
        verify(freehandMapper).deleteById(8L);
        verify(likeRecordMapper).deleteByTarget(LikeTargetType.FREEHAND.getCode(), 8L);
        verify(s3Client, times(2)).deleteObject(any(DeleteObjectRequest.class));
    }
}
