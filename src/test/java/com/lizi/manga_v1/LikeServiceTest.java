package com.lizi.manga_v1;

import com.lizi.manga_v1.Exception.BusinessException;
import com.lizi.manga_v1.annotation.RequireLogin;
import com.lizi.manga_v1.controller.LikeController;
import com.lizi.manga_v1.entity.Freehand;
import com.lizi.manga_v1.entity.Image;
import com.lizi.manga_v1.mapper.FreehandMapper;
import com.lizi.manga_v1.mapper.ImageMapper;
import com.lizi.manga_v1.mapper.LikeRecordMapper;
import com.lizi.manga_v1.model.dto.LikeToggleDTO;
import com.lizi.manga_v1.model.vo.LikeStatusVO;
import com.lizi.manga_v1.model.vo.UserVO;
import com.lizi.manga_v1.service.impl.LikeServiceImpl;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;

import static com.lizi.manga_v1.constant.RedisConstants.USER_LOGIN_STATE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LikeServiceTest {

    @Mock
    private LikeRecordMapper likeRecordMapper;

    @Mock
    private ImageMapper imageMapper;

    @Mock
    private FreehandMapper freehandMapper;

    @InjectMocks
    private LikeServiceImpl likeService;

    @Test
    void likingImageInsertsRecordAndIncreasesCount() {
        when(imageMapper.getById(8L)).thenReturn(image(8L, 2), image(8L, 3));
        when(likeRecordMapper.exists(3L, 1, 8L)).thenReturn(false);
        when(likeRecordMapper.insertIgnore(3L, 1, 8L)).thenReturn(1);

        LikeStatusVO result = likeService.toggle(dto("image", 8L), loginRequest());

        assertTrue(result.isLiked());
        assertEquals(3L, result.getLikeCount());
        verify(imageMapper).increaseLikeCount(8L);
        verify(likeRecordMapper, never()).delete(anyLong(), anyInt(), anyLong());
    }

    @Test
    void unlikingImageRemovesRecordAndDecreasesCount() {
        when(imageMapper.getById(8L)).thenReturn(image(8L, 3), image(8L, 2));
        when(likeRecordMapper.exists(3L, 1, 8L)).thenReturn(true);
        when(likeRecordMapper.delete(3L, 1, 8L)).thenReturn(1);

        LikeStatusVO result = likeService.toggle(dto("image", 8L), loginRequest());

        assertFalse(result.isLiked());
        assertEquals(2L, result.getLikeCount());
        verify(imageMapper).decreaseLikeCount(8L);
        verify(likeRecordMapper, never()).insertIgnore(anyLong(), anyInt(), anyLong());
    }

    @Test
    void freehandUsesItsOwnTargetTypeCode() {
        Freehand before = new Freehand();
        before.setId(9L);
        before.setLikeCount(0);
        Freehand after = new Freehand();
        after.setId(9L);
        after.setLikeCount(1);
        when(freehandMapper.getById(9L)).thenReturn(before, after);
        when(likeRecordMapper.exists(3L, 2, 9L)).thenReturn(false);
        when(likeRecordMapper.insertIgnore(3L, 2, 9L)).thenReturn(1);

        LikeStatusVO result = likeService.toggle(dto("freehand", 9L), loginRequest());

        assertTrue(result.isLiked());
        assertEquals(1L, result.getLikeCount());
        verify(freehandMapper).increaseLikeCount(9L);
    }

    @Test
    void likingMissingTargetIsRejected() {
        when(imageMapper.getById(99L)).thenReturn(null);

        BusinessException error = assertThrows(BusinessException.class,
                () -> likeService.toggle(dto("image", 99L), loginRequest()));

        assertEquals(404, error.getCode());
        verify(likeRecordMapper, never()).insertIgnore(anyLong(), anyInt(), anyLong());
    }

    @Test
    void toggleRequiresLogin() throws NoSuchMethodException {
        assertTrue(LikeController.class.getDeclaredMethod("toggle", LikeToggleDTO.class, HttpServletRequest.class)
                .isAnnotationPresent(RequireLogin.class));
    }

    private MockHttpServletRequest loginRequest() {
        UserVO user = new UserVO();
        user.setId(3L);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.getSession().setAttribute(USER_LOGIN_STATE, user);
        return request;
    }

    private LikeToggleDTO dto(String targetType, Long targetId) {
        LikeToggleDTO dto = new LikeToggleDTO();
        dto.setTargetType(targetType);
        dto.setTargetId(targetId);
        return dto;
    }

    private Image image(Long id, Integer likeCount) {
        Image image = new Image();
        image.setId(id);
        image.setLikeCount(likeCount);
        return image;
    }
}
