package com.lizi.manga_v1.mapper;

import com.lizi.manga_v1.entity.User;
import jakarta.validation.constraints.NotBlank;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface UserMapper {

    void register(User user);

    @Select("select 1 from user where email=#{email}")
    Integer getEmailCount(String email);

    @Select("SELECT * FROM user WHERE username = #{userName} and password = #{password}")
    User CountIsExist(@NotBlank String userName, @NotBlank String password);

    @Select("select password from user where username = #{userName}")
    String getPassword(@NotBlank String userName);

    @Update("UPDATE user SET avatar = #{address}  WHERE id = #{userID}")
    void uploadAvatar(String address, Long userID);

    User getById(Long id);

    List<User> listUsers(@Param("keyword") String keyword,
                         @Param("offset") int offset,
                         @Param("pageSize") int pageSize);

    Long countUsers(@Param("keyword") String keyword);

    void updateUser(User user);

    void deleteById(Long id);
}
