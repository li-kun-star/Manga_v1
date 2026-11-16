package com.lizi.manga_v1.mapper;

import com.lizi.manga_v1.entity.Comic;
import com.lizi.manga_v1.model.vo.ComicVO;
import com.lizi.manga_v1.model.vo.EpisodeVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ComicMapper {
    void add(Comic comic);

    @Select("select ep_no,total_page from comic_episode where comic_id = #{comicID} order by ep_no")
    List<EpisodeVO> getEpisode(Long comicID);

    List<ComicVO> listComics(@Param("keyword") String keyword,
                             @Param("sortBy") String sortBy,
                             @Param("offset") int offset,
                             @Param("pageSize") int pageSize);

    Long countComics(@Param("keyword") String keyword);

    @Select("select id,title,cover,comic.total_chapters,sort from comic where id = #{id} and is_deleted = 0")
    ComicVO getById(Long id);
}
