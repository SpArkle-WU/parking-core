package cn.wolfcode.business.security;

import cn.wolfcode.business.domain.BusParkingGarage;
import cn.wolfcode.common.utils.SecurityUtils;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

/** Shared data boundary for the existing parking CRUD services. */
public abstract class GarageScopedService<M extends BaseMapper<T>, T> extends ServiceImpl<M, T> {
    @Autowired protected GarageAccess garageAccess;
    @Autowired private AssetIntegrity assetIntegrity;

    protected Long garageOf(T entity) {
        return (Long) new BeanWrapperImpl(entity).getPropertyValue(entity instanceof BusParkingGarage ? "id" : "garageId");
    }

    private Wrapper<T> scoped(Wrapper<T> wrapper) {
        if (wrapper == null) wrapper = new QueryWrapper<T>();
        if (!(wrapper instanceof AbstractWrapper)) throw new IllegalArgumentException("Unsupported query wrapper");
        garageAccess.scope((AbstractWrapper<?, ?, ?>) wrapper, getEntityClass() == BusParkingGarage.class ? "id" : "garage_id");
        return wrapper;
    }

    @Override public List<T> list(Wrapper<T> wrapper) { return super.list(scoped(wrapper)); }
    @Override public T getOne(Wrapper<T> wrapper, boolean throwEx) { return super.getOne(scoped(wrapper), throwEx); }
    @Override public T getById(Serializable id) {
        if (id == null) throw new IllegalArgumentException("ID 不能为空");
        T entity = super.getById(id);
        if (entity == null) throw new IllegalArgumentException("记录不存在");
        garageAccess.require(garageOf(entity));
        return entity;
    }
    @Override public boolean save(T entity) {
        if (new BeanWrapperImpl(entity).getPropertyValue("id") != null) throw new IllegalArgumentException("新增记录不能指定 ID");
        if (entity instanceof BusParkingGarage) {
            if (!SecurityUtils.isAdmin(SecurityUtils.getUserId())) throw new AccessDeniedException("仅管理员可创建车库");
        } else { garageAccess.require(garageOf(entity)); }
        assetIntegrity.validate(entity, null);
        return super.save(entity);
    }
    @Override public boolean updateById(T entity) {
        BeanWrapperImpl bean = new BeanWrapperImpl(entity);
        T previous = getById((Serializable) bean.getPropertyValue("id"));
        if (!(entity instanceof BusParkingGarage)) {
            if (garageOf(entity) == null) bean.setPropertyValue("garageId", garageOf(previous));
            if (!Objects.equals(garageOf(previous), garageOf(entity))) throw new IllegalArgumentException("不允许直接变更所属车库");
        }
        assetIntegrity.validate(entity, previous);
        return super.updateById(entity);
    }
    @Override public boolean removeById(Serializable id) { assetIntegrity.beforeDelete(getById(id)); return super.removeById(id); }
    @Override public boolean removeByIds(Collection<? extends Serializable> ids) {
        if (ids == null || ids.isEmpty()) throw new IllegalArgumentException("ID 列表不能为空");
        for (Serializable id : ids) assetIntegrity.beforeDelete(getById(id));
        return super.removeByIds(ids);
    }
}
