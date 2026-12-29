<template>
  <div class="carousel-container">
    <div class="carousel-wrapper">
      <div class="carousel-track" :style="{ height: height }">
        <div 
          v-for="(slide, index) in slides"
          :key="index"
          class="carousel-slide"
          :class="{ active: index === currentIndex }"
        >
          <img
            v-if="!failedImages[index]"
            :src="slide.image"
            :alt="slide.title || `轮播图 ${index + 1}`"
            :loading="index === 0 ? 'eager' : 'lazy'"
            decoding="async"
            @error="handleImageError(index)"
          />
          <div v-if="slide.title || slide.description" class="carousel-overlay">
            <h2 v-if="slide.title">{{ slide.title }}</h2>
            <p v-if="slide.description">{{ slide.description }}</p>
          </div>
        </div>
      </div>

      <button v-if="showArrows && slides.length > 1" @click="prevSlide" class="carousel-arrow arrow-left">
        ‹
      </button>
      <button v-if="showArrows && slides.length > 1" @click="nextSlide" class="carousel-arrow arrow-right">
        ›
      </button>

      <div v-if="showIndicators && slides.length > 1" class="carousel-indicators">
        <button 
          v-for="(_, index) in slides"
          :key="index"
          @click="goToSlide(index)"
          :class="{ active: index === currentIndex }"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'

const props = defineProps({
  slides: {
    type: Array,
    default: () => [
      {
        image: '/covers/articles/banner-campus.jpg',
        title: '美丽校园',
        description: '记录校园生活的美好瞬间'
      },
      {
        image: '/covers/articles/banner-study.jpg',
        title: '学习时光',
        description: '分享学习心得与成长历程'
      },
      {
        image: '/covers/articles/banner-tech.jpg',
        title: '技术分享',
        description: '探索技术的无限可能'
      }
    ]
  },
  interval: {
    type: Number,
    default: 4000
  },
  autoplay: {
    type: Boolean,
    default: true
  },
  showArrows: {
    type: Boolean,
    default: true
  },
  showIndicators: {
    type: Boolean,
    default: true
  },
  height: {
    type: String,
    default: '450px'
  }
})

const currentIndex = ref(0)
const failedImages = ref({})
let timer = null

const nextSlide = () => {
  currentIndex.value = (currentIndex.value + 1) % props.slides.length
}

const prevSlide = () => {
  currentIndex.value = (currentIndex.value - 1 + props.slides.length) % props.slides.length
}

const goToSlide = (index) => {
  currentIndex.value = index
}

const handleImageError = (index) => {
  // 图片失败时隐藏 img，露出轨道的渐变背景+文字 overlay，不留空白/破图
  failedImages.value = { ...failedImages.value, [index]: true }
}

onMounted(() => {
  if (props.autoplay && props.interval > 0) {
    timer = setInterval(nextSlide, props.interval)
  }
})

onUnmounted(() => {
  if (timer) {
    clearInterval(timer)
  }
})
</script>

<style scoped>
.carousel-container {
  width: 100%;
  position: relative;
}

.carousel-wrapper {
  position: relative;
  max-width: 1200px;
  margin: 0 auto;
  overflow: hidden;
  border-radius: 10px;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.15);
}

.carousel-track {
  position: relative;
  width: 100%;
  background: radial-gradient(560px 300px at 88% -20%, rgba(198,242,78,0.55), transparent 60%), radial-gradient(480px 280px at -10% 115%, rgba(94,234,212,0.35), transparent 60%), linear-gradient(135deg, #17171a 0%, #23231c 100%);
}

.carousel-slide {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  opacity: 0;
  transition: opacity 0.8s ease-in-out;
}

.carousel-slide.active {
  opacity: 1;
}

.carousel-slide img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.carousel-overlay {
  position: absolute;
  bottom: 0;
  left: 0;
  right: 0;
  padding: 40px;
  background: linear-gradient(to top, rgba(0, 0, 0, 0.7) 0%, transparent 100%);
  color: white;
}

.carousel-overlay h2 {
  margin: 0 0 10px;
  font-size: 28px;
}

.carousel-overlay p {
  margin: 0;
  font-size: 16px;
  opacity: 0.9;
}

.carousel-arrow {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  width: 50px;
  height: 50px;
  background: rgba(255, 255, 255, 0.9);
  border: none;
  border-radius: 50%;
  cursor: pointer;
  font-size: 32px;
  color: var(--v3-ink);
  opacity: 0;
  transition: opacity 0.3s;
  z-index: 10;
}

.carousel-wrapper:hover .carousel-arrow {
  opacity: 1;
}

.carousel-arrow:hover {
  background: var(--md-surface-container-low);
  transform: translateY(-50%) scale(1.1);
}

.arrow-left {
  left: 20px;
}

.arrow-right {
  right: 20px;
}

.carousel-indicators {
  position: absolute;
  bottom: 20px;
  left: 50%;
  transform: translateX(-50%);
  display: flex;
  gap: 12px;
  z-index: 10;
}

.carousel-indicators button {
  width: 40px;
  height: 4px;
  background: rgba(255, 255, 255, 0.3);
  border: none;
  border-radius: 2px;
  cursor: pointer;
  transition: all 0.3s;
}

.carousel-indicators button:hover {
  background: rgba(255, 255, 255, 0.5);
}

.carousel-indicators button.active {
  background: var(--md-surface-container-low);
  width: 50px;
}

@media (max-width: 768px) {
  .carousel-arrow {
    width: 40px;
    height: 40px;
    font-size: 24px;
    opacity: 1;
  }
  
  .carousel-overlay {
    padding: 20px;
  }
  
  .carousel-overlay h2 {
    font-size: 20px;
  }
  
  .carousel-overlay p {
    font-size: 14px;
  }
}
</style>