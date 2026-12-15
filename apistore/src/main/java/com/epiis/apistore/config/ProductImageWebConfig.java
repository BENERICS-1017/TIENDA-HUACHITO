package com.epiis.apistore.config;

import com.epiis.apistore.business.ProductImageStorage;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class ProductImageWebConfig implements WebMvcConfigurer {
  private final ProductImageStorage storage;

  public ProductImageWebConfig(ProductImageStorage storage) {
    this.storage = storage;
  }

  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    registry
        .addResourceHandler("/product-images/**")
        .addResourceLocations(storage.resourceLocation())
        .setCacheControl(CacheControl.noCache());
  }
}
